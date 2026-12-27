package safemama.chatbot;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import safemama.admin.entity.Csps;
import safemama.admin.repository.CspsRepository;
import safemama.chatbot.model.Chatbot;
import safemama.chatbot.model.MessageEducatif;
import safemama.chatbot.model.NiveauGravite;
import safemama.chatbot.model.RoleUtilisateur;
import safemama.chatbot.repository.ChatbotRepository;
import safemama.chatbot.repository.MessageEducatifRepository;
import safemama.chatbot.service.MistralClientService;
import safemama.communication.entity.AppelVocal;
import safemama.communication.entity.MotifAppel;
import safemama.communication.entity.StatutExecutionRappel;
import safemama.communication.repository.RappelRepository;
import safemama.security.dto.LoginRequest;
import safemama.security.entity.Role;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.JournalAccesRepository;
import safemama.security.repository.UtilisateurRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests d'intégration de bout en bout du Module 6 (Chatbot & Education sanitaire).
 * - JWT réel (login + Argon2id)
 * - Flyway réel (H2 en mode PostgreSQL)
 * - ChatbotService, AnonymisationService, GardeFouService, BaseConnaissance (réelle) et CspsCentreSanteAdapter réels
 * - MistralClientService mocké UNIQUEMENT (API distante externe) — le reste du flot est 100% réel
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Module 6 — Chatbot & Education sanitaire : intégration JWT + Flyway")
class Module6ChatbotIntegrationTest {

    private static final String PATIENTE_PHONE = "+22670112233";
    private static final String PATIENTE_PWD = "PatientPass@2026";
    private static final String PATIENTE2_PHONE = "+22670442244";
    private static final String PATIENTE2_PWD = "Patient2Pass@2026";
    private static final String MEDECIN_PHONE = "+22670887766";
    private static final String MEDECIN_PWD = "MedecinPass@2026";
    private static final String ADMIN_PHONE = "+22670000001";
    private static final String ADMIN_PWD = "AdminPass@2026";
    private static final String SAGE_FEMME_PHONE = "+22670998877";
    private static final String SAGE_FEMME_PWD = "SageFemme@2026";
    private static final String NOMINAL_PROMPT = "comment prendre soin de mon post-partum ?";
    private static final String CRITIQUE_PROMPT = "J'ai des saignements intenses depuis hier soir, mon numero est 70112233";

    @Autowired private MockMvc mockMvc;
    @Autowired private JsonMapper jsonMapper;
    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private JournalAccesRepository journalAccesRepository;
    @Autowired private ChatbotRepository chatbotRepository;
    @Autowired private MessageEducatifRepository messageEducatifRepository;
    @Autowired private CspsRepository cspsRepository;
    @Autowired private RappelRepository rappelRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockitoBean private MistralClientService mistralClientService;

    private Utilisateur patiente;
    private Utilisateur medecin;
    private safemama.admin.entity.Csps csps;

    @BeforeEach
    void setUp() {
        chatbotRepository.deleteAll();
        messageEducatifRepository.deleteAll();
        rappelRepository.deleteAll();
        journalAccesRepository.deleteAll();
        utilisateurRepository.deleteAll();
        cspsRepository.deleteAll();

        csps = cspsRepository.save(Csps.builder()
                .nom("CSPS Kalgondin")
                .localite("Ouagadougou")
                .actif(true)
                .build());

        patiente = utilisateurRepository.save(Utilisateur.builder()
                .nom("Ouedraogo")
                .prenom("Amina")
                .numeroTelephone(PATIENTE_PHONE)
                .motDePasseHash(passwordEncoder.encode(PATIENTE_PWD))
                .role(Role.PATIENTE)
                .actif(true)
                .build());

        utilisateurRepository.save(Utilisateur.builder()
                .nom("Bado")
                .prenom("Fatou")
                .numeroTelephone(PATIENTE2_PHONE)
                .motDePasseHash(passwordEncoder.encode(PATIENTE2_PWD))
                .role(Role.PATIENTE)
                .actif(true)
                .build());

        medecin = utilisateurRepository.save(Utilisateur.builder()
                .nom("Sawadogo")
                .prenom("Dr Alex")
                .numeroTelephone(MEDECIN_PHONE)
                .motDePasseHash(passwordEncoder.encode(MEDECIN_PWD))
                .role(Role.AGENT_SANTE)
                .fonction("Médecin")
                .actif(true)
                .csps(csps)
                .build());

        utilisateurRepository.save(Utilisateur.builder()
                .nom("Zongo")
                .prenom("Admin")
                .numeroTelephone(ADMIN_PHONE)
                .motDePasseHash(passwordEncoder.encode(ADMIN_PWD))
                .role(Role.ADMIN)
                .actif(true)
                .build());

        lenient().when(mistralClientService.appelerMistral(anyString(), eq(RoleUtilisateur.PATIENTE), anyList()))
                .thenReturn("Repos, hydratation et écoute de votre corps. Parlez-en à votre professionnel de santé.");
        lenient().when(mistralClientService.appelerMistral(anyString(), eq(RoleUtilisateur.MEDECIN), anyList()))
                .thenReturn("Conseil brouillon : soutien périnéal léger et surveillance des symptômes.");
    }

    private String login(String phone, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new LoginRequest(phone, password))))
                .andExpect(status().isOk())
                .andReturn();
        return jsonMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asString();
    }

    private void seedEducationalMessage() {
        MessageEducatif msg = new MessageEducatif();
        msg.setTitre("Soins post-partum");
        msg.setContenu("Après la naissance, écoutez votre corps, reposez-vous et consultez votre CSPS si des douleurs persistent.");
        msg.setCategorie("post-partum");
        msg.setReferenceSource("Guide SafeMama — Post-partum");
        msg.setPublie(true);
        msg.setMedecinAuteurId(medecin.getId());
        msg.setDatePublication(LocalDateTime.now());
        messageEducatifRepository.save(msg);
    }

    // ------------------------------------------------------------------
    // Sécurité : endpoints sensibles fermés sans token
    // ------------------------------------------------------------------
    @Test
    @DisplayName("Accès anonyme refusé sur tous les endpoints du chatbot (401)")
    void shouldRejectAnonymousAccessToChatbotEndpoints() throws Exception {
        mockMvc.perform(post("/api/v1/chatbot/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\":\"comment prendre soin de mon post-partum ?\",\"sessionId\":\"x\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/chatbot/historique").param("sessionId", "anything"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/chatbot/stats"))
                .andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------------
    // Coupe-circuit CRITIQUE : orientation CSPS + appel vocal réel (Module 5 -> Module 4)
    // ------------------------------------------------------------------
    @Test
    @DisplayName("Coupe-circuit critique : orientation CSPS, anonymisation, aucune génération Mistral")
    void shouldProcessPatientRiskPromptWithLiveCspsOrientation() throws Exception {
        String token = login(PATIENTE_PHONE, PATIENTE_PWD);

        Map<String, Object> body = new HashMap<>();
        body.put("prompt", CRITIQUE_PROMPT);
        body.put("sessionId", "sess-crit-1");

        mockMvc.perform(post("/api/v1/chatbot/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.graviteDetectee").value("CRITIQUE"))
                .andExpect(jsonPath("$.orientationProfessionnel").value(true))
                .andExpect(jsonPath("$.informationDisponible").value(true))
                .andExpect(jsonPath("$.sessionId").value("sess-crit-1"))
                .andExpect(jsonPath("$.reponse").value(org.hamcrest.Matchers.containsString("ALERTE URGENTE")))
                .andExpect(jsonPath("$.reponse").value(org.hamcrest.Matchers.containsString("CSPS Kalgondin")));

        // Mistral n'est JAMAIS appelé en mode coupe-circuit CRITIQUE
        verify(mistralClientService, never()).appelerMistral(anyString(), eq(RoleUtilisateur.PATIENTE), anyList());

        // Persistance en base (Flyway) : le message est stocké, tel que anonymisé
        List<Chatbot> messages = chatbotRepository.findBySessionIdOrderByDateCreationAsc("sess-crit-1");
        assertThat(messages).hasSize(1);
        Chatbot saved = messages.get(0);
        assertThat(saved.getGraviteDetectee()).isEqualTo(NiveauGravite.CRITIQUE);
        assertThat(saved.isOrientationCspsEffectuee()).isTrue();
        assertThat(saved.getUtilisateurId()).isEqualTo(patiente.getId());
        assertThat(saved.getPrompt()).doesNotContain("70112233");
        assertThat(saved.getReponse()).contains("ALERTE URGENTE");

        // Le Module 5 a bien remonté un appel critique au Module 4 (appel réel, providers en mode mock)
        List<AppelVocal> appels = rappelRepository.findAll().stream()
                .filter(r -> r instanceof AppelVocal)
                .map(r -> (AppelVocal) r)
                .filter(a -> MotifAppel.ALERTE_CRITIQUE.equals(a.getMotifAppel()))
                .toList();
        assertThat(appels).hasSize(1);
        assertThat(appels.get(0).getPatienteId()).isEqualTo(patiente.getId());
        assertThat(appels.get(0).getStatutExecution()).isEqualTo(StatutExecutionRappel.ENVOYE);
    }

    // ------------------------------------------------------------------
    // Anti-IDOR : une patiente ne peut pas réutiliser la session d'une autre
    // ------------------------------------------------------------------
    @Test
    @DisplayName("Anti-IDOR : la session d'une autre patiente est refusée (403 ACCES_SESSION_REFUSE)")
    void shouldForbidSecondPatientAccessingForeignSession() throws Exception {
        seedEducationalMessage();
        String tokenA = login(PATIENTE_PHONE, PATIENTE_PWD);

        Map<String, Object> body = new HashMap<>();
        body.put("prompt", NOMINAL_PROMPT);
        body.put("sessionId", "sess-int-a");
        mockMvc.perform(post("/api/v1/chatbot/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionId").value("sess-int-a"));

        String tokenB = login(PATIENTE2_PHONE, PATIENTE2_PWD);
        mockMvc.perform(post("/api/v1/chatbot/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(body)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCES_SESSION_REFUSE"));

        // La session de la patiente 1 est intacte : aucun message de la patiente 2 n'a été créé
        assertThat(chatbotRepository.findBySessionIdOrderByDateCreationAsc("sess-int-a")).hasSize(1);
    }

    // ------------------------------------------------------------------
    // RBAC : statistiques réservées à l'ADMIN
    // ------------------------------------------------------------------
    @Test
    @DisplayName("RBAC : /stats réservé à l'ADMIN (PATIENTE et AGENT refusés), admin y accède")
    void shouldEnforceStatsAccessForAdminAndDenyOtherRoles() throws Exception {
        seedEducationalMessage();
        String tokenPatient = login(PATIENTE_PHONE, PATIENTE_PWD);
        String tokenMedecin = login(MEDECIN_PHONE, MEDECIN_PWD);
        String tokenAdmin = login(ADMIN_PHONE, ADMIN_PWD);

        // Patient communique une fois (hors CHAÎNE de test admin — isolé par setUp)
        Map<String, Object> body = new HashMap<>();
        body.put("prompt", NOMINAL_PROMPT);
        body.put("sessionId", "sess-stats");
        mockMvc.perform(post("/api/v1/chatbot/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenPatient)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(body)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/chatbot/stats")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenPatient))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/chatbot/stats")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenMedecin))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/chatbot/stats")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMessages").value(1))
                .andExpect(jsonPath("$.totalSessions").value(1));
    }

    // ------------------------------------------------------------------
    // RAG nominal : persistance, sources documentaires et garde PDF/gardes fou
    // ------------------------------------------------------------------
    @Test
    @DisplayName("RAG nominal : réponse conforme, sources documentaires, persistance en base")
    void shouldReturnGroundedAnswerWithDocumentSources() throws Exception {
        seedEducationalMessage();
        String token = login(PATIENTE_PHONE, PATIENTE_PWD);

        Map<String, Object> body = new HashMap<>();
        body.put("prompt", NOMINAL_PROMPT);
        body.put("sessionId", "sess-rag");

        mockMvc.perform(post("/api/v1/chatbot/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.graviteDetectee").value("AUCUN"))
                .andExpect(jsonPath("$.informationDisponible").value(true))
                .andExpect(jsonPath("$.references").isArray())
                .andExpect(jsonPath("$.reponse").value(org.hamcrest.Matchers.containsString("Repos")));

        // Mistral est appelé avec les sources du RAG local (base réelle)
        verify(mistralClientService, times(1))
                .appelerMistral(anyString(), eq(RoleUtilisateur.PATIENTE), org.mockito.ArgumentMatchers.argThat(
                        src -> src.size() == 1 && "Guide SafeMama — Post-partum".equals(src.get(0).referenceSource())));

        List<Chatbot> messages = chatbotRepository.findBySessionIdOrderByDateCreationAsc("sess-rag");
        assertThat(messages).hasSize(1);
        assertThat(messages.get(0).getUtilisateurId()).isEqualTo(patiente.getId());
        assertThat(messages.get(0).getReponse()).contains("Repos");
    }

    // ------------------------------------------------------------------
    // RAG sans source : réponse limite, aucune génération Mistral
    // ------------------------------------------------------------------
    @Test
    @DisplayName("RAG sans source documentaire : message de limite, pas d'appel Mistral")
    void shouldReturnLimitMessageWhenNoEducationalSources() throws Exception {
        String token = login(PATIENTE_PHONE, PATIENTE_PWD);

        Map<String, Object> body = new HashMap<>();
        body.put("prompt", "zvkp-wqbn-ongu-zqdp-non-des-tokens");
        body.put("sessionId", "sess-no-source");

        mockMvc.perform(post("/api/v1/chatbot/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.informationDisponible").value(false))
                .andExpect(jsonPath("$.orientationProfessionnel").value(true))
                .andExpect(jsonPath("$.references").isEmpty());

        verify(mistralClientService, never()).appelerMistral(anyString(), eq(RoleUtilisateur.PATIENTE), anyList());
    }

    // ------------------------------------------------------------------
    // Rédaction éditoriale (médecin) : Mistral mocké, message non publié, persistance
    // ------------------------------------------------------------------
    @Test
    @DisplayName("Rédaction éditoriale médecin : brouillon non publié, persisté avec l'auteur médecin")
    void shouldRedigerConseilAsMedecin() throws Exception {
        String token = login(MEDECIN_PHONE, MEDECIN_PWD);

        Map<String, Object> body = new HashMap<>();
        body.put("prompt", "Conseil prénatal pour la rééducation périnéale après accouchement");

        mockMvc.perform(post("/api/v1/chatbot/medecin/rediger-conseil")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publie").value(false))
                .andExpect(jsonPath("$.titre").exists())
                .andExpect(jsonPath("$.contenu").value(org.hamcrest.Matchers.containsString("Conseil brouillon")));

        verify(mistralClientService, times(1))
                .appelerMistral(anyString(), eq(RoleUtilisateur.MEDECIN), anyList());

        List<MessageEducatif> messages = messageEducatifRepository.findAll();
        assertThat(messages).hasSize(1);
        assertThat(messages.get(0).getMedecinAuteurId()).isEqualTo(medecin.getId());
        assertThat(messages.get(0).isPublie()).isFalse();
        assertThat(messages.get(0).getTitre()).contains("Brouillon");
    }

    @Test
    @DisplayName("Rédaction éditoriale : un agent de santé non médecin est refusé (403)")
    void shouldRejectNonMedecinAgentOnRedigerConseil() throws Exception {
        // Un autre agent de santé, sans fonction de médecin (ex. Sage-femme)
        Utilisateur sageFemme = utilisateurRepository.save(Utilisateur.builder()
                .nom("Barro")
                .prenom("Sylvie")
                .numeroTelephone(SAGE_FEMME_PHONE)
                .motDePasseHash(passwordEncoder.encode(SAGE_FEMME_PWD))
                .role(Role.AGENT_SANTE)
                .fonction("Sage-femme")
                .actif(true)
                .csps(csps)
                .build());
        String token = login(SAGE_FEMME_PHONE, SAGE_FEMME_PWD);

        Map<String, Object> body = new HashMap<>();
        body.put("prompt", "Conseil prénatal pour la sage-femme");

        mockMvc.perform(post("/api/v1/chatbot/medecin/rediger-conseil")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(body)))
                .andExpect(status().isForbidden());

        verify(mistralClientService, never()).appelerMistral(anyString(), eq(RoleUtilisateur.MEDECIN), anyList());
        assertThat(messageEducatifRepository.findAll()).isEmpty();
    }
}
