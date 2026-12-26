package safemama;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import safemama.admin.entity.Csps;
import safemama.admin.repository.CspsRepository;
import safemama.communication.entity.AppelVocal;
import safemama.communication.entity.MotifAppel;
import safemama.communication.entity.Rappel;
import safemama.communication.entity.ResultatAppel;
import safemama.communication.entity.StatutExecutionRappel;
import safemama.communication.entity.TypeDestinataire;
import safemama.communication.provider.BbgSmsProvider;
import safemama.communication.provider.OrangeSmsProvider;
import safemama.communication.provider.PlivoVoiceCallProvider;
import safemama.communication.repository.IncidentFournisseurRepository;
import safemama.communication.repository.RappelRepository;
import safemama.communication.service.RendezVousCommunicationCallback;
import safemama.security.entity.Role;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.UtilisateurRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests d'intégration bout en bout du Module 4 (Communication et rappels) :
 * - Enchaînement SMS (08h-19h) -> Appel vocal (09h-18h) -> Retour DTMF Plivo (1/2) + callback Module 3
 * - Respect strict de l'ordre SMS avant Appel (AGT-08)
 * - Panne Orange SMS -> basculement automatique BBG SMS + visibilité ADM-06 + résolution d'incident
 * - Double panne Orange + BBG -> statut ECHEC (ENF-21) puis reprise automatique dès rétablissement
 * - Patiente non joignable -> épuisement des tentatives -> NON_JOINTE + escalade accompagnant (ACC-01)
 * - Appel d'alerte critique depuis Module 5 même à 22h30 sans donnée médicale (PAT-09)
 * - Rejet des contenus médicaux sensibles, RBAC, anti-IDOR par CSPS et sécurité du webhook Plivo
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(Module4CommunicationIntegrationTest.TestCommunicationOverrides.class)
class Module4CommunicationIntegrationTest {

    private static final String ADMIN_PHONE = "+22670900001";
    private static final String AGENT_CSPS1_PHONE = "+22670900002";
    private static final String AGENT_CSPS2_PHONE = "+22670900003";
    private static final String PATIENTE_PHONE = "+22670900004";
    private static final String STRONG_PWD = "SafeMama@2026!";
    private static final String WEBHOOK_SECRET = "test-plivo-webhook-secret";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private UtilisateurRepository utilisateurRepository;

    @Autowired
    private CspsRepository cspsRepository;

    @Autowired
    private RappelRepository rappelRepository;

    @Autowired
    private IncidentFournisseurRepository incidentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private OrangeSmsProvider orangeSmsProvider;

    @Autowired
    private BbgSmsProvider bbgSmsProvider;

    @Autowired
    private PlivoVoiceCallProvider plivoVoiceCallProvider;

    @Autowired
    private MutableTestClock testClock;

    @Autowired
    private RecordingRendezVousCallback recordingCallback;

    private Csps csps1;
    private Csps csps2;

    @BeforeEach
    void setUp() {
        // Horloge fixée par défaut à 10h00 heure Burkina Faso (dans les plages SMS 08h-19h et Appels 09h-18h)
        testClock.setInstant(Instant.parse("2026-12-28T10:00:00Z"));
        recordingCallback.clear();
        orangeSmsProvider.setPanneSimulee(false);
        bbgSmsProvider.setPanneSimulee(false);
        plivoVoiceCallProvider.setPanneSimulee(false);

        csps1 = findOrCreateCsps("CSPS Kalgondin M4", "Ouagadougou");
        csps2 = findOrCreateCsps("CSPS Tanghin M4", "Ouagadougou");

        ensureUser(ADMIN_PHONE, "Admin", "M4", Role.ADMIN, null);
        ensureUser(AGENT_CSPS1_PHONE, "Agent", "Csps1", Role.AGENT_SANTE, csps1);
        ensureUser(AGENT_CSPS2_PHONE, "Agent", "Csps2", Role.AGENT_SANTE, csps2);
        ensureUser(PATIENTE_PHONE, "Patiente", "M4", Role.PATIENTE, csps1);
    }

    @AfterEach
    void tearDown() {
        orangeSmsProvider.setPanneSimulee(false);
        bbgSmsProvider.setPanneSimulee(false);
        plivoVoiceCallProvider.setPanneSimulee(false);
        incidentRepository.deleteAll();
        rappelRepository.deleteAll();
    }

    @Test
    @DisplayName("1. Chaîne complète : SMS à 08h30 (Orange) -> Appel reporté à 09h00 (Plivo) -> Webhook DTMF touche 1 -> Callback Module 3")
    void chaineComplete_smsPuisAppelPuisConfirmationDtmf() throws Exception {
        // 08h30 : plage SMS ouverte (08h-19h), plage Appel fermée (ouvre à 09h)
        testClock.setInstant(Instant.parse("2026-12-28T08:30:00Z"));
        String agentToken = login(AGENT_CSPS1_PHONE, STRONG_PWD);

        Map<String, Object> body = Map.ofEntries(
                Map.entry("rendezVousId", 101L),
                Map.entry("patienteId", 501L),
                Map.entry("cspsId", csps1.getId()),
                Map.entry("nomCsps", "CSPS Kalgondin"),
                Map.entry("dateRendezVous", "29/12/2026"),
                Map.entry("heureRendezVous", "08h30"),
                Map.entry("documentsAApporter", "Apportez votre carnet bleu et pièce d'identité"),
                Map.entry("patienteNom", "Aminata Ouedraogo"),
                Map.entry("patienteTelephone", "70112233"),
                Map.entry("accompagnantNom", "Moussa Ouedraogo"),
                Map.entry("accompagnantTelephone", "70112244")
        );

        MvcResult progRes = mockMvc.perform(post("/api/v1/communications/chaines-rappel")
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sms.typeRappel").value("SMS"))
                .andExpect(jsonPath("$.sms.expediteur").value("SafeMama"))
                .andExpect(jsonPath("$.sms.destinataireTelephone").value("+22670112233"))
                .andExpect(jsonPath("$.appelPatiente.typeRappel").value("APPEL_VOCAL"))
                .andExpect(jsonPath("$.appelPatiente.motifAppel").value("CONFIRMATION_RDV"))
                .andExpect(jsonPath("$.appelPatiente.dateProgrammation").value("2026-12-28T09:00:00Z"))
                .andReturn();

        JsonNode root = jsonMapper.readTree(progRes.getResponse().getContentAsString());
        Long smsId = root.path("sms").path("id").asLong();
        Long appelId = root.path("appelPatiente").path("id").asLong();
        String contenuSms = root.path("sms").path("contenuSms").asString();
        assertThat(contenuSms.length()).isLessThanOrEqualTo(160);
        assertThat(contenuSms).doesNotContain("è", "é", "ê", "ç");

        // Avant envoi du SMS, relancer manuellement l'appel doit être refusé (AGT-08 : SMS toujours avant appel)
        mockMvc.perform(post("/api/v1/communications/rappels/" + appelId + "/relancer")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isBadRequest());

        // Cycle 1 à 08h30 : seul le SMS part (l'appel est programmé à 09h00)
        mockMvc.perform(post("/api/v1/communications/executer-file")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.envoyes").value(1));

        mockMvc.perform(get("/api/v1/communications/rappels/" + smsId)
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statutExecution").value("ENVOYE"))
                .andExpect(jsonPath("$.fournisseurUtilise").value("ORANGE_SMS"))
                .andExpect(jsonPath("$.basculementSecours").value(false));

        // On avance l'horloge à 09h05 : l'appel vocal part via Plivo
        testClock.setInstant(Instant.parse("2026-12-28T09:05:00Z"));
        mockMvc.perform(post("/api/v1/communications/executer-file")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.envoyes").value(1));

        MvcResult appelRes = mockMvc.perform(get("/api/v1/communications/rappels/" + appelId)
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statutExecution").value("ENVOYE"))
                .andExpect(jsonPath("$.fournisseurUtilise").value("PLIVO_VOICE"))
                .andReturn();
        String refPlivo = jsonMapper.readTree(appelRes.getResponse().getContentAsString())
                .path("referenceExterne").asString();

        // Retour webhook Plivo : patiente appuie sur touche 1 ("Je viens")
        mockMvc.perform(post("/api/v1/communications/webhooks/plivo/dtmf")
                        .header("X-SafeMama-Webhook-Secret", WEBHOOK_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of(
                                "referenceExterne", refPlivo,
                                "toucheDtmf", "1",
                                "repondu", true
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultatAppel").value("CONFIRME"))
                .andExpect(jsonPath("$.toucheDtmf").value("1"));

        // Le callback Module 3 a bien été notifié !
        assertThat(recordingCallback.confirmedRdvIds).containsExactly(101L);
    }

    @Test
    @DisplayName("2. Panne Orange SMS -> basculement automatique BBG SMS -> visible dans le suivi ADM-06 + résolution")
    void panneOrange_basculeAutomatiquementSurBbgEtVisibleDansAdm06() throws Exception {
        String adminToken = login(ADMIN_PHONE, STRONG_PWD);

        // Admin simule une panne Orange SMS
        mockMvc.perform(post("/api/v1/admin/communications/simulation-panne")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of(
                                "fournisseur", "ORANGE_SMS",
                                "panneActive", true
                        ))))
                .andExpect(status().isOk());

        // Programmation d'un SMS seul
        MvcResult progRes = mockMvc.perform(post("/api/v1/communications/chaines-rappel")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of(
                                "rendezVousId", 202L,
                                "cspsId", csps1.getId(),
                                "nomCsps", "CSPS Kalgondin",
                                "dateRendezVous", "30/12/2026",
                                "heureRendezVous", "09h00",
                                "patienteTelephone", "70223344",
                                "inclureAppelVocal", false
                        ))))
                .andExpect(status().isCreated())
                .andReturn();

        Long smsId = jsonMapper.readTree(progRes.getResponse().getContentAsString())
                .path("sms").path("id").asLong();

        // Exécution : Orange échoue -> BBG SMS prend le relais automatiquement
        mockMvc.perform(post("/api/v1/communications/executer-file")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.envoyes").value(1));

        mockMvc.perform(get("/api/v1/communications/rappels/" + smsId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statutExecution").value("ENVOYE"))
                .andExpect(jsonPath("$.fournisseurUtilise").value("BBG_SMS"))
                .andExpect(jsonPath("$.basculementSecours").value(true));

        // Suivi ADM-06 : l'incident et le basculement sont bien remontés à l'administrateur
        MvcResult suiviRes = mockMvc.perform(get("/api/v1/admin/communications/suivi")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.envoisBbgSms").value(1))
                .andExpect(jsonPath("$.basculementsSecours").value(1))
                .andExpect(jsonPath("$.alerteIncidentFournisseur").value(true))
                .andExpect(jsonPath("$.incidentsNonResolus").value(1))
                .andExpect(jsonPath("$.derniersIncidents[0].fournisseurPrincipal").value("ORANGE_SMS"))
                .andExpect(jsonPath("$.derniersIncidents[0].fournisseurSecours").value("BBG_SMS"))
                .andExpect(jsonPath("$.derniersIncidents[0].basculementReussi").value(true))
                .andReturn();

        Long incidentId = jsonMapper.readTree(suiviRes.getResponse().getContentAsString())
                .path("derniersIncidents").get(0).path("id").asLong();

        // L'administrateur marque l'incident résolu
        mockMvc.perform(patch("/api/v1/admin/communications/incidents/" + incidentId + "/resoudre")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolu").value(true));
    }

    @Test
    @DisplayName("3. ENF-21 : double panne Orange + BBG -> ECHEC (jamais compté envoyé) puis reprise auto au rétablissement")
    void doublePanneSms_echecPuisRepriseAutomatique() throws Exception {
        String adminToken = login(ADMIN_PHONE, STRONG_PWD);
        orangeSmsProvider.setPanneSimulee(true);
        bbgSmsProvider.setPanneSimulee(true);

        MvcResult progRes = mockMvc.perform(post("/api/v1/communications/chaines-rappel")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of(
                                "rendezVousId", 303L,
                                "cspsId", csps1.getId(),
                                "nomCsps", "CSPS Kalgondin",
                                "dateRendezVous", "30/12/2026",
                                "heureRendezVous", "10h00",
                                "patienteTelephone", "70334455",
                                "inclureAppelVocal", false
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long smsId = jsonMapper.readTree(progRes.getResponse().getContentAsString())
                .path("sms").path("id").asLong();

        // Tentative 1 : échec total -> statut ECHEC, jamais ENVOYE
        mockMvc.perform(post("/api/v1/communications/executer-file")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.envoyes").value(0))
                .andExpect(jsonPath("$.echoues").value(1));

        mockMvc.perform(get("/api/v1/communications/rappels/" + smsId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statutExecution").value("ECHEC"))
                .andExpect(jsonPath("$.nombreTentatives").value(1));

        // BBG revient en ligne, on avance de 35 minutes (délai retry = 30 min) -> reprise automatique réussie !
        bbgSmsProvider.setPanneSimulee(false);
        testClock.setInstant(Instant.parse("2026-12-28T10:35:00Z"));

        mockMvc.perform(post("/api/v1/communications/executer-file")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.envoyes").value(1));

        mockMvc.perform(get("/api/v1/communications/rappels/" + smsId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statutExecution").value("ENVOYE"))
                .andExpect(jsonPath("$.nombreTentatives").value(2))
                .andExpect(jsonPath("$.fournisseurUtilise").value("BBG_SMS"));
    }

    @Test
    @DisplayName("4. PAT-04 / ACC-01 : patiente non joignable après 2 tentatives -> NON_JOINTE + escalade appel accompagnant")
    void patienteNonJoignable_declencheEscaladeAccompagnantEtCallbackNonJointe() throws Exception {
        String agentToken = login(AGENT_CSPS1_PHONE, STRONG_PWD);

        MvcResult progRes = mockMvc.perform(post("/api/v1/communications/chaines-rappel")
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of(
                                "rendezVousId", 404L,
                                "patienteId", 804L,
                                "cspsId", csps1.getId(),
                                "nomCsps", "CSPS Kalgondin",
                                "dateRendezVous", "30/12/2026",
                                "heureRendezVous", "08h00",
                                "patienteTelephone", "70445566",
                                "accompagnantNom", "Issa Zongo",
                                "accompagnantTelephone", "70445599",
                                "maxTentatives", 2
                        ))))
                .andExpect(status().isCreated())
                .andReturn();

        Long appelPatienteId = jsonMapper.readTree(progRes.getResponse().getContentAsString())
                .path("appelPatiente").path("id").asLong();

        // 10h00 : envoi du SMS
        mockMvc.perform(post("/api/v1/communications/executer-file")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.envoyes").value(1));

        // 10h35 : tentative 1 de l'appel patiente
        testClock.setInstant(Instant.parse("2026-12-28T10:35:00Z"));
        mockMvc.perform(post("/api/v1/communications/executer-file")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.envoyes").value(1));

        // Retour non répondu sur tentative 1/2 -> doit rester PROGRAMME pour tentative 2
        mockMvc.perform(post("/api/v1/communications/rappels/" + appelPatienteId + "/retour-appel")
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of("repondu", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statutExecution").value("PROGRAMME"))
                .andExpect(jsonPath("$.resultatAppel").value("NON_REPONDU"))
                .andExpect(jsonPath("$.escaladeEffectuee").value(false));

        // 11h10 : tentative 2/2 de l'appel patiente
        testClock.setInstant(Instant.parse("2026-12-28T11:10:00Z"));
        mockMvc.perform(post("/api/v1/communications/executer-file")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.envoyes").value(1));

        // Retour non répondu sur tentative 2/2 -> épuisement -> NON_JOINTE + création appel accompagnant
        mockMvc.perform(post("/api/v1/communications/rappels/" + appelPatienteId + "/retour-appel")
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of("repondu", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statutExecution").value("ECHEC"))
                .andExpect(jsonPath("$.resultatAppel").value("NON_REPONDU"))
                .andExpect(jsonPath("$.escaladeEffectuee").value(true));

        assertThat(recordingCallback.nonJointeRdvIds).containsExactly(404L);

        // Vérifie que l'appel vers l'accompagnant a bien été programmé en base
        List<Rappel> rappelsRdv = rappelRepository.findByRendezVousIdOrderByDateProgrammationAsc(404L);
        AppelVocal appelAccompagnant = rappelsRdv.stream()
                .filter(AppelVocal.class::isInstance)
                .map(AppelVocal.class::cast)
                .filter(a -> a.getTypeDestinataire() == TypeDestinataire.ACCOMPAGNANT)
                .findFirst()
                .orElseThrow();

        assertThat(appelAccompagnant.getDestinataireTelephone()).isEqualTo("+22670445599");
        assertThat(appelAccompagnant.getMotifAppel()).isEqualTo(MotifAppel.RELANCE_ACCOMPAGNANT);
        assertThat(appelAccompagnant.getStatutExecution()).isEqualTo(StatutExecutionRappel.PROGRAMME);
        assertThat(appelAccompagnant.getScriptVocal()).contains("CSPS Kalgondin M4");

        // Exécution immédiate de l'appel accompagnant à 11h10
        mockMvc.perform(post("/api/v1/communications/executer-file")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.envoyes").value(1));

        AppelVocal recharge = (AppelVocal) rappelRepository.findById(appelAccompagnant.getId()).orElseThrow();
        assertThat(recharge.getStatutExecution()).isEqualTo(StatutExecutionRappel.ENVOYE);
        assertThat(recharge.getResultatAppel()).isEqualTo(ResultatAppel.EN_ATTENTE);
    }

    @Test
    @DisplayName("5. Module 5 -> Module 4 : appel d'alerte critique à 22h30 part immédiatement sans donnée médicale (PAT-09)")
    void alerteCritique_partImmediatementMemeLaNuitSansDonneeMedicale() throws Exception {
        testClock.setInstant(Instant.parse("2026-12-28T22:30:00Z"));
        String agentToken = login(AGENT_CSPS1_PHONE, STRONG_PWD);

        MvcResult res = mockMvc.perform(post("/api/v1/communications/alertes-critiques/appel")
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of(
                                "patienteId", 900L,
                                "cspsId", csps1.getId(),
                                "nomCsps", "CSPS Kalgondin",
                                "patienteNom", "Fatou Compaore",
                                "patienteTelephone", "70556677",
                                "executerImmediatement", true
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.motifAppel").value("ALERTE_CRITIQUE"))
                .andExpect(jsonPath("$.statutExecution").value("ENVOYE"))
                .andExpect(jsonPath("$.fournisseurUtilise").value("PLIVO_VOICE"))
                .andReturn();

        String script = jsonMapper.readTree(res.getResponse().getContentAsString()).path("scriptVocal").asString();
        assertThat(script.toLowerCase()).doesNotContain("saignement", "hemorragie", "diagnostic", "symptome");
    }

    @Test
    @DisplayName("6. Confidentialité (PAT-09), sécurité RBAC, anti-IDOR par CSPS, annulation (PAT-05) et webhook protégé")
    void securiteRbacAntiIdorConfidentialiteEtWebhook() throws Exception {
        String agent1Token = login(AGENT_CSPS1_PHONE, STRONG_PWD);
        String agent2Token = login(AGENT_CSPS2_PHONE, STRONG_PWD);
        String patienteToken = login(PATIENTE_PHONE, STRONG_PWD);

        // 1. Contenu médical interdit dans un SMS personnalisé -> 400 CONFIDENTIALITE_COMMUNICATION_VIOLATION
        mockMvc.perform(post("/api/v1/communications/chaines-rappel")
                        .header("Authorization", "Bearer " + agent1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of(
                                "rendezVousId", 601L,
                                "cspsId", csps1.getId(),
                                "nomCsps", "CSPS Kalgondin",
                                "dateRendezVous", "30/12/2026",
                                "heureRendezVous", "09h00",
                                "patienteTelephone", "70667788",
                                "contenuSmsPersonnalise", "SafeMama: Venez pour votre diagnostic de paludisme"
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CONFIDENTIALITE_COMMUNICATION_VIOLATION"));

        // 2. Une patiente ne peut pas programmer de rappels -> 403
        mockMvc.perform(post("/api/v1/communications/chaines-rappel")
                        .header("Authorization", "Bearer " + patienteToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of(
                                "rendezVousId", 602L,
                                "cspsId", csps1.getId(),
                                "nomCsps", "CSPS Kalgondin",
                                "dateRendezVous", "30/12/2026",
                                "heureRendezVous", "09h00",
                                "patienteTelephone", "70667788"
                        ))))
                .andExpect(status().isForbidden());

        // 3. Agent 1 crée un rappel sur CSPS 1 -> Agent 2 (CSPS 2) ne peut pas le consulter (anti-IDOR) -> 403
        MvcResult created = mockMvc.perform(post("/api/v1/communications/chaines-rappel")
                        .header("Authorization", "Bearer " + agent1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of(
                                "rendezVousId", 603L,
                                "cspsId", csps1.getId(),
                                "nomCsps", "CSPS Kalgondin",
                                "dateRendezVous", "30/12/2026",
                                "heureRendezVous", "09h00",
                                "patienteTelephone", "70667789"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long smsId = jsonMapper.readTree(created.getResponse().getContentAsString())
                .path("sms").path("id").asLong();

        mockMvc.perform(get("/api/v1/communications/rappels/" + smsId)
                        .header("Authorization", "Bearer " + agent2Token))
                .andExpect(status().isForbidden());

        // 4. Un agent de santé ne peut pas ouvrir le tableau ADM-06 réservé à ADMIN -> 403
        mockMvc.perform(get("/api/v1/admin/communications/suivi")
                        .header("Authorization", "Bearer " + agent1Token))
                .andExpect(status().isForbidden());

        // 5. Webhook Plivo avec mauvais secret -> 403
        mockMvc.perform(post("/api/v1/communications/webhooks/plivo/dtmf")
                        .header("X-SafeMama-Webhook-Secret", "mauvais-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of(
                                "referenceExterne", "SIM-PLIVO-FAKE",
                                "toucheDtmf", "1"
                        ))))
                .andExpect(status().isForbidden());

        // 6. Annulation des rappels en attente pour le RDV 603 (PAT-05) -> 2 rappels annulés (SMS + Appel)
        mockMvc.perform(patch("/api/v1/communications/rendez-vous/603/annuler")
                        .header("Authorization", "Bearer " + agent1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rappelsAnnules").value(2));
    }

    @Test
    @DisplayName("7. Durcissement audit : cloisonnement /executer-file par CSPS, ADM-06 ENF-21 strict, idempotence DTMF et filtres GET")
    void auditDurcissement_cloisonnementExecuterFileCompteursEnf21EtIdempotenceDtmf() throws Exception {
        String adminToken = login(ADMIN_PHONE, STRONG_PWD);
        String agent1Token = login(AGENT_CSPS1_PHONE, STRONG_PWD);
        String agent2Token = login(AGENT_CSPS2_PHONE, STRONG_PWD);

        // Agent 1 crée un rappel sur CSPS 1
        MvcResult progRes = mockMvc.perform(post("/api/v1/communications/chaines-rappel")
                        .header("Authorization", "Bearer " + agent1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of(
                                "rendezVousId", 701L,
                                "cspsId", csps1.getId(),
                                "nomCsps", "CSPS Kalgondin",
                                "dateRendezVous", "30/12/2026",
                                "heureRendezVous", "09h00",
                                "patienteTelephone", "70778899"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long appelId = jsonMapper.readTree(progRes.getResponse().getContentAsString())
                .path("appelPatiente").path("id").asLong();

        // Retour DTMF refusé tant que l'appel n'a jamais été déclenché (nombreTentatives == 0)
        mockMvc.perform(post("/api/v1/communications/rappels/" + appelId + "/retour-appel")
                        .header("Authorization", "Bearer " + agent1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of("toucheDtmf", "1"))))
                .andExpect(status().isBadRequest());

        // Agent 2 (CSPS 2) déclenche /executer-file -> 0 traité car le rappel appartient au CSPS 1 !
        mockMvc.perform(post("/api/v1/communications/executer-file")
                        .header("Authorization", "Bearer " + agent2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.traites").value(0))
                .andExpect(jsonPath("$.envoyes").value(0));

        // Double panne SMS -> ADM-06 ne doit PAS compter l'échec dans envoisBbgSms (ENF-21)
        orangeSmsProvider.setPanneSimulee(true);
        bbgSmsProvider.setPanneSimulee(true);
        mockMvc.perform(post("/api/v1/communications/executer-file")
                        .header("Authorization", "Bearer " + agent1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.echoues").value(1));

        mockMvc.perform(get("/api/v1/admin/communications/suivi")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.echecs").value(1))
                .andExpect(jsonPath("$.envoyes").value(0))
                .andExpect(jsonPath("$.envoisBbgSms").value(0))
                .andExpect(jsonPath("$.basculementsSecours").value(0));

        // Rétablissement et exécution SMS puis Appel
        orangeSmsProvider.setPanneSimulee(false);
        bbgSmsProvider.setPanneSimulee(false);
        testClock.setInstant(Instant.parse("2026-12-28T10:35:00Z"));
        mockMvc.perform(post("/api/v1/communications/executer-file")
                        .header("Authorization", "Bearer " + agent1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.envoyes").value(2)); // SMS puis appel dans le même lot !

        // Double envoi webhook DTMF "1" -> idempotent : callback Module 3 appelé 1 seule fois
        mockMvc.perform(post("/api/v1/communications/rappels/" + appelId + "/retour-appel")
                        .header("Authorization", "Bearer " + agent1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of("toucheDtmf", "1"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultatAppel").value("CONFIRME"));

        mockMvc.perform(post("/api/v1/communications/rappels/" + appelId + "/retour-appel")
                        .header("Authorization", "Bearer " + agent1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of("toucheDtmf", "1"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultatAppel").value("CONFIRME"));

        assertThat(recordingCallback.confirmedRdvIds).containsExactly(701L);

        // Tentative contradictoire CONFIRME -> REFUSE refusée (400)
        mockMvc.perform(post("/api/v1/communications/rappels/" + appelId + "/retour-appel")
                        .header("Authorization", "Bearer " + agent1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of("toucheDtmf", "2"))))
                .andExpect(status().isBadRequest());

        // GET /api/v1/communications/rappels paginé (vérifie RappelSpecifications avec paramètres null et non-null)
        mockMvc.perform(get("/api/v1/communications/rappels")
                        .header("Authorization", "Bearer " + agent1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2));

        // Agent 2 ne voit aucun rappel du CSPS 1
        mockMvc.perform(get("/api/v1/communications/rappels")
                        .header("Authorization", "Bearer " + agent2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));

        // Paramètre de requête / chemin invalide -> 400 INVALID_PARAMETER (jamais 500)
        mockMvc.perform(get("/api/v1/communications/rappels?statut=INVALIDE")
                        .header("Authorization", "Bearer " + agent1Token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));

        mockMvc.perform(get("/api/v1/communications/rappels/pas-un-id")
                        .header("Authorization", "Bearer " + agent1Token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));

        // Corps retour-appel vide {} -> 400 (ne doit pas marquer NON_REPONDU silencieusement)
        mockMvc.perform(post("/api/v1/communications/rappels/" + appelId + "/retour-appel")
                        .header("Authorization", "Bearer " + agent1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        // Documentation OpenAPI 3 / Swagger bien générée avec les endpoints du Module 4
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/communications/chaines-rappel']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/admin/communications/suivi']").exists());
    }

    private Csps findOrCreateCsps(String nom, String localite) {
        return cspsRepository.findAll().stream()
                .filter(c -> c.getNom().equalsIgnoreCase(nom) && c.getLocalite().equalsIgnoreCase(localite))
                .findFirst()
                .orElseGet(() -> cspsRepository.save(Csps.builder()
                        .nom(nom)
                        .localite(localite)
                        .actif(true)
                        .build()));
    }

    private void ensureUser(String phone, String nom, String prenom, Role role, Csps csps) {
        if (utilisateurRepository.findByNumeroTelephone(phone).isEmpty()) {
            utilisateurRepository.save(Utilisateur.builder()
                    .nom(nom)
                    .prenom(prenom)
                    .numeroTelephone(phone)
                    .motDePasseHash(passwordEncoder.encode(STRONG_PWD))
                    .role(role)
                    .csps(csps)
                    .actif(true)
                    .build());
        }
    }

    private String login(String phone, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of(
                                "identifiant", phone,
                                "motDePasse", password
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        return jsonMapper.readTree(result.getResponse().getContentAsString()).path("accessToken").asString();
    }

    @TestConfiguration
    static class TestCommunicationOverrides {

        @Bean
        @Primary
        MutableTestClock testCommunicationClock() {
            return new MutableTestClock(Instant.parse("2026-12-28T10:00:00Z"), ZoneId.of("Africa/Ouagadougou"));
        }

        @Bean
        RecordingRendezVousCallback recordingRendezVousCallback() {
            return new RecordingRendezVousCallback();
        }
    }

    static class MutableTestClock extends Clock {
        private Instant current;
        private final ZoneId zone;

        MutableTestClock(Instant initial, ZoneId zone) {
            this.current = initial;
            this.zone = zone;
        }

        void setInstant(Instant instant) {
            this.current = instant;
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new MutableTestClock(current, zone);
        }

        @Override
        public Instant instant() {
            return current;
        }
    }

    static class RecordingRendezVousCallback implements RendezVousCommunicationCallback {
        final List<Long> confirmedRdvIds = new ArrayList<>();
        final List<Long> refusedRdvIds = new ArrayList<>();
        final List<Long> nonJointeRdvIds = new ArrayList<>();

        void clear() {
            confirmedRdvIds.clear();
            refusedRdvIds.clear();
            nonJointeRdvIds.clear();
        }

        @Override
        public void onPresenceConfirmee(Long rendezVousId) {
            confirmedRdvIds.add(rendezVousId);
        }

        @Override
        public void onPresenceRefusee(Long rendezVousId) {
            refusedRdvIds.add(rendezVousId);
        }

        @Override
        public void onPatienteNonJointe(Long rendezVousId) {
            nonJointeRdvIds.add(rendezVousId);
        }
    }
}
