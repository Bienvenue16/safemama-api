package safemama;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.http.MediaType;
import tools.jackson.databind.json.JsonMapper;
import safemama.admin.entity.Csps;
import safemama.admin.repository.CspsRepository;
import safemama.communication.repository.RappelRepository;
import safemama.security.entity.Role;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.JournalAccesRepository;
import safemama.security.repository.UtilisateurRepository;
import safemama.security.dto.LoginRequest;
import safemama.Repository.PatienteRepository;
import safemama.Repository.DossierSuiviRepository;
import safemama.Repository.ConsultationRepository;
import safemama.chatbot.repository.MessageEducatifRepository;
import safemama.rendezvous.repository.RendezVousRepository;
import safemama.chatbot.model.MessageEducatif;
import safemama.Entity.DossierSuivi;
import safemama.Entity.Patiente;
import safemama.Entity.TypeDateReference;
import safemama.Entity.Consultation;
import safemama.Entity.TypeConsultation;
import safemama.Entity.ProfilAlphabetisation;
import safemama.Entity.StatutMaternite;
import safemama.Entity.CanalCommunication;
import safemama.Entity.CanalConsultation;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests d'intégration des nouveaux endpoints AGENT_SANTE :
 * GET /api/v1/patientes (liste) + GET /api/v1/patientes/{id} (détail)
 * + GET /api/v1/rendezvous (liste) + GET /api/v1/agent/dashboard.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Endpoints agent de santé — liste patientes, détail patiente, rendez-vous, tableau de bord")
class Module7AgentEndpointsIntegrationTest {

    private static final String AGENT_PHONE = "+22670223344";
    private static final String AGENT_PWD = "AgentPass@2026";
    private static final String PATIENT_USER_PHONE = "+22670445566";
    private static final String PATIENT_USER_PWD = "PatientPass@2026";

    @Autowired private MockMvc mockMvc;
    @Autowired private JsonMapper jsonMapper;
    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private JournalAccesRepository journalAccesRepository;
    @Autowired private CspsRepository cspsRepository;
    @Autowired private PatienteRepository patienteRepository;
    @Autowired private DossierSuiviRepository dossierSuiviRepository;
    @Autowired private ConsultationRepository consultationRepository;
    @Autowired private MessageEducatifRepository messageEducatifRepository;
    @Autowired private RendezVousRepository rendezVousRepository;
    @Autowired private RappelRepository rappelRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Utilisateur agent;
    private Utilisateur patienteUtilisateur;
    private Csps csps;
    private Patiente patiente;

    @org.junit.jupiter.api.AfterEach
    void teardown() {
        consultationRepository.deleteAll();
        dossierSuiviRepository.deleteAll();
        rendezVousRepository.deleteAll();
        messageEducatifRepository.deleteAll();
        patienteRepository.deleteAll();
        journalAccesRepository.deleteAll();
        utilisateurRepository.deleteAll();
        cspsRepository.deleteAll();
        rappelRepository.deleteAll();
    }

    @BeforeEach
    void setUp() {
        rappelRepository.deleteAll();
        consultationRepository.deleteAll();
        dossierSuiviRepository.deleteAll();
        rendezVousRepository.deleteAll();
        messageEducatifRepository.deleteAll();
        journalAccesRepository.deleteAll();
        patienteRepository.deleteAll();
        utilisateurRepository.deleteAll();
        cspsRepository.deleteAll();

        csps = cspsRepository.save(Csps.builder()
                .nom("CSPS Ouagadougou")
                .localite("Ouagadougou")
                .actif(true)
                .build());

        agent = utilisateurRepository.save(Utilisateur.builder()
                .nom("Compaore")
                .prenom("Sétima")
                .numeroTelephone(AGENT_PHONE)
                .motDePasseHash(passwordEncoder.encode(AGENT_PWD))
                .role(Role.AGENT_SANTE)
                .actif(true)
                .csps(csps)
                .build());

        patienteUtilisateur = utilisateurRepository.save(Utilisateur.builder()
                .nom("Zongo")
                .prenom("Aminata")
                .numeroTelephone(PATIENT_USER_PHONE)
                .motDePasseHash(passwordEncoder.encode(PATIENT_USER_PWD))
                .role(Role.PATIENTE)
                .actif(true)
                .build());

        patiente = patienteRepository.save(Patiente.builder()
                .nom("Sawadogo")
                .prenom("Aïcha")
                .age(27)
                .village("Pissy")
                .adresse("Secteur 1")
                .profilAlphabetisation(ProfilAlphabetisation.LETTREE)
                .statutMaternite(StatutMaternite.ENCEINTE)
                .canalCommunicationPrefere(CanalCommunication.SMS)
                .canalConsultation(CanalConsultation.PRESENTIEL_CSPS)
                .numeroTelephone("+22670112233")
                .csps(csps)
                .consentementDate(Instant.now())
                .enrolePar(agent)
                .build());

        // Dossier réel + consultation du jour
        DossierSuivi dossier = dossierSuiviRepository.save(DossierSuivi.builder()
                .patiente(patiente)
                .dateCreation(LocalDate.now())
                .typeDateReference(TypeDateReference.DERNIERES_REGLES)
                .dateReference(LocalDate.now().minusWeeks(8))
                .build());

        consultationRepository.save(Consultation.builder()
                .dossier(dossier)
                .dateConsultation(LocalDate.now())
                .typeConsultation(TypeConsultation.CPN)
                .observations("Consultation de suivi")
                .professionnel(agent)
                .build());

        // Conseil publié
        MessageEducatif conseil = new MessageEducatif();
        conseil.setTitre("Bien dormir pendant la grossesse");
        conseil.setContenu("Dormez au moins 7 heures par nuit.");
        conseil.setCategorie("Grossesse");
        conseil.setReferenceSource("Guide OMS");
        conseil.setPublie(true);
        conseil.setMedecinAuteurId(agent.getId());
        conseil.setDatePublication(LocalDateTime.now());
        messageEducatifRepository.save(conseil);
    }

    private String login(String phone, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new LoginRequest(phone, password))))
                .andExpect(status().isOk())
                .andReturn();
        return jsonMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asString();
    }

    @Test
    @DisplayName("GET /api/v1/patientes — la liste ne montre que les patientes du CSPS de l'agent")
    void listePatientes_AGENT_SANTE() throws Exception {
        String token = login(AGENT_PHONE, AGENT_PWD);

        mockMvc.perform(get("/api/v1/patientes")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].id").value(patiente.getId()))
                .andExpect(jsonPath("$[0].prenom").value("Aïcha"))
                .andExpect(jsonPath("$[0].nombreConsultations").value(1))
                .andExpect(jsonPath("$[0].derniereConsultationDate").exists());
    }

    @Test
    @DisplayName("GET /api/v1/patientes/{id} — détail d'une patiente du CSPS")
    void detailPatiente_AGENT_SANTE() throws Exception {
        String token = login(AGENT_PHONE, AGENT_PWD);

        mockMvc.perform(get("/api/v1/patientes/{id}", patiente.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(patiente.getId()))
                .andExpect(jsonPath("$.nom").value("Sawadogo"))
                .andExpect(jsonPath("$.statutMaternite").value("ENCEINTE"))
                .andExpect(jsonPath("$.cspsId").value(csps.getId()));
    }

    @Test
    @DisplayName("GET /api/v1/patientes/{id} — patiente inexistante → 404")
    void detailPatiente_404() throws Exception {
        String token = login(AGENT_PHONE, AGENT_PWD);

        mockMvc.perform(get("/api/v1/patientes/{id}", 99999)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/v1/rendezvous — liste des rendez-vous du CSPS (vide ou peuple)")
    void listeRendezVous_AGENT_SANTE() throws Exception {
        String token = login(AGENT_PHONE, AGENT_PWD);

        mockMvc.perform(get("/api/v1/rendezvous")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    @DisplayName("GET /api/v1/agent/dashboard — KPI réels du CSPS")
    void tableauDeBord_AGENT_SANTE() throws Exception {
        String token = login(AGENT_PHONE, AGENT_PWD);

        mockMvc.perform(get("/api/v1/agent/dashboard")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.patientesSuivies").value(1))
                .andExpect(jsonPath("$.consultationsAujourdHui").value(1))
                .andExpect(jsonPath("$.conseilsPublies").value(1))
                .andExpect(jsonPath("$.consultationsDuJour[0].id").exists());
    }

    @Test
    @DisplayName("GET /api/v1/agent/dashboard — PATIENTE → 403")
    void tableauDeBord_refusePourPATIENTE() throws Exception {
        String token = login(PATIENT_USER_PHONE, PATIENT_USER_PWD);

        mockMvc.perform(get("/api/v1/agent/dashboard")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }
}
