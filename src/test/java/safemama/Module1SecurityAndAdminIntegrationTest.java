package safemama;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import safemama.admin.dto.CreateCompteRequest;
import safemama.admin.dto.CspsRequest;
import safemama.admin.dto.RegleCalendrierRequest;
import safemama.admin.repository.CspsRepository;
import safemama.admin.repository.RegleCalendrierRepository;
import safemama.security.dto.ChangePasswordRequest;
import safemama.security.dto.LoginRequest;
import safemama.security.entity.Role;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.JournalAccesRepository;
import safemama.security.repository.UtilisateurRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests d'intégration de bout en bout du Module 1 (Socle, Sécurité JWT/Argon2id/RBAC et Administration).
 * Exécutés sur le profil "test" (H2 en mode PostgreSQL + migrations Flyway réelles).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Module1SecurityAndAdminIntegrationTest {

    private static final String ADMIN_PHONE = "+22670000001";
    private static final String ADMIN_PASSWORD = "AdminPassword@2026";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private UtilisateurRepository utilisateurRepository;

    @Autowired
    private CspsRepository cspsRepository;

    @Autowired
    private RegleCalendrierRepository regleCalendrierRepository;

    @Autowired
    private JournalAccesRepository journalAccesRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        // Nettoyage dans l'ordre des clés étrangères pour isoler chaque scénario de test
        journalAccesRepository.deleteAll();
        regleCalendrierRepository.findAll().stream()
                .filter(r -> r.getVersion() > 1)
                .forEach(regleCalendrierRepository::delete);
        regleCalendrierRepository.findAll().stream()
                .filter(r -> r.getVersion() == 1)
                .findFirst()
                .ifPresent(v1 -> {
                    v1.setActif(true);
                    regleCalendrierRepository.save(v1);
                });
        utilisateurRepository.deleteAll();
        cspsRepository.deleteAll();

        // Création d'un administrateur de test haché en Argon2id
        utilisateurRepository.save(Utilisateur.builder()
                .nom("Zongo")
                .prenom("Admin")
                .numeroTelephone(ADMIN_PHONE)
                .email("admin@safemama.test")
                .motDePasseHash(passwordEncoder.encode(ADMIN_PASSWORD))
                .role(Role.ADMIN)
                .actif(true)
                .build());
    }

    @Test
    @DisplayName("Connexion (+226 auto), accès /me et révocation immédiate du JWT après logout")
    void shouldLoginAccessProfileAndRevokeJwtOnLogout() throws Exception {
        // Saisie sans +226 : doit être normalisée automatiquement en +22670000001
        String token = loginAndExtractToken("70 00 00 01", ADMIN_PASSWORD);

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numeroTelephone").value(ADMIN_PHONE))
                .andExpect(jsonPath("$.role").value("ADMIN"));

        // Déconnexion → incrémente tokenVersion côté serveur
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());

        // Le même token JWT doit être rejeté immédiatement (401)
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("Message d'erreur neutre sur mauvais mot de passe puis blocage brute-force après 5 échecs")
    void shouldLockAccountAfterMaxFailedAttempts() throws Exception {
        String badLoginJson = jsonMapper.writeValueAsString(new LoginRequest(ADMIN_PHONE, "MauvaisPass123"));

        // 4 premiers échecs → 401 avec message neutre
        for (int i = 0; i < 4; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(badLoginJson))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                    .andExpect(jsonPath("$.message").value("Numéro ou mot de passe incorrect"));
        }

        // 5e échec → verrouillage temporaire (429)
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badLoginJson))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));

        // Même avec le bon mot de passe, le compte reste bloqué
        String goodLoginJson = jsonMapper.writeValueAsString(new LoginRequest(ADMIN_PHONE, ADMIN_PASSWORD));
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(goodLoginJson))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
    }

    @Test
    @DisplayName("ADM-03 : Création CSPS, blocage doublon insensible à la casse (409) et désactivation")
    void shouldManageCspsAndRejectDuplicate() throws Exception {
        String adminToken = loginAndExtractToken(ADMIN_PHONE, ADMIN_PASSWORD);
        CspsRequest req = new CspsRequest("CSPS Secteur 15", "Ouagadougou");

        MvcResult createResult = mockMvc.perform(post("/api/v1/admin/csps")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nom").value("CSPS Secteur 15"))
                .andExpect(jsonPath("$.actif").value(true))
                .andReturn();

        Long cspsId = jsonMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // Doublon insensible à la casse → 409 Conflict
        CspsRequest duplicate = new CspsRequest("csps secteur 15", "ouagadougou");
        mockMvc.perform(post("/api/v1/admin/csps")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(duplicate)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));

        // Désactivation logique
        mockMvc.perform(patch("/api/v1/admin/csps/{id}/desactiver", cspsId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actif").value(false));
    }

    @Test
    @DisplayName("ADM-01/02 & RBAC : Création agent, refus accès admin (403), doublon (409) et révocation à la désactivation")
    void shouldEnforceRbacAndRevokeSessionWhenAccountDisabled() throws Exception {
        // Accès anonyme → 401
        mockMvc.perform(get("/api/v1/admin/csps"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        String adminToken = loginAndExtractToken(ADMIN_PHONE, ADMIN_PASSWORD);
        Long cspsId = createCsps(adminToken, "CSPS Patte d'Oie", "Ouagadougou");

        // Création d'un agent de santé rattaché au CSPS
        CreateCompteRequest agentReq = new CreateCompteRequest(
                "Ouédraogo", "Awa", "70112233", "awa@csps.bf",
                "AgentPass@2026", Role.AGENT_SANTE, "Sage-femme", null, cspsId
        );
        MvcResult agentRes = mockMvc.perform(post("/api/v1/admin/comptes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(agentReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numeroTelephone").value("+22670112233"))
                .andExpect(jsonPath("$.role").value("AGENT_SANTE"))
                .andReturn();

        Long agentId = jsonMapper.readTree(agentRes.getResponse().getContentAsString()).get("id").asLong();

        // Doublon de numéro → 409 "Numéro déjà utilisé"
        mockMvc.perform(post("/api/v1/admin/comptes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(agentReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Numéro déjà utilisé"));

        // L'agent se connecte mais n'a PAS accès à la zone ADMIN (RBAC → 403)
        String agentToken = loginAndExtractToken("70112233", "AgentPass@2026");
        mockMvc.perform(get("/api/v1/admin/csps")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + agentToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // L'admin désactive le compte de l'agent → session révoquée immédiatement
        mockMvc.perform(patch("/api/v1/admin/comptes/{id}/desactiver", agentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actif").value(false));

        // Le JWT déjà émis de l'agent ne fonctionne plus (401)
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + agentToken))
                .andExpect(status().isUnauthorized());

        // Tentative de reconnexion sur compte désactivé → 403 (message AGT-01)
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new LoginRequest("70112233", "AgentPass@2026"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Compte désactivé, contactez l'administrateur"));

        // Double désactivation refusée (400 — scénario erreur ADM-02)
        mockMvc.perform(patch("/api/v1/admin/comptes/{id}/desactiver", agentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_ERROR"));
    }

    @Test
    @DisplayName("ADM-04 : Règles du calendrier versionnées (v1 → v2) et rejet des valeurs négatives")
    void shouldVersionCalendarRulesAndRejectInvalidValues() throws Exception {
        String adminToken = loginAndExtractToken(ADMIN_PHONE, ADMIN_PASSWORD);

        // Version 1 par défaut insérée par Flyway
        mockMvc.perform(get("/api/v1/admin/regles-calendrier/active")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.nombreCpn").value(8))
                .andExpect(jsonPath("$.nombreCpnCles").value(4));

        // Valeur négative → 400 VALIDATION_ERROR avec le champ en erreur
        RegleCalendrierRequest invalidReq = new RegleCalendrierRequest(8, 4, 45, 75, -5, 14, 21, "Invalide");
        mockMvc.perform(put("/api/v1/admin/regles-calendrier")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(invalidReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.delaiRattrapageMemeMoisJours").exists());

        // Mise à jour valide → crée la version 2 active tout en conservant v1 dans l'historique
        RegleCalendrierRequest validReq = new RegleCalendrierRequest(8, 4, 45, 75, 10, 15, 21, "Mise à jour 2026");
        mockMvc.perform(put("/api/v1/admin/regles-calendrier")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(validReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2))
                .andExpect(jsonPath("$.delaiRattrapageMemeMoisJours").value(10))
                .andExpect(jsonPath("$.actif").value(true));

        mockMvc.perform(get("/api/v1/admin/regles-calendrier/historique")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].version").value(2))
                .andExpect(jsonPath("$[1].version").value(1))
                .andExpect(jsonPath("$[1].actif").value(false));
    }

    @Test
    @DisplayName("ADM-05 & ENF-14 : Statistiques générales (0 sans erreur) et consultation du journal des accès")
    void shouldReturnStatisticsAndAuditLogs() throws Exception {
        String adminToken = loginAndExtractToken(ADMIN_PHONE, ADMIN_PASSWORD);

        mockMvc.perform(get("/api/v1/admin/statistiques")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombrePatientesInscrites").value(0))
                .andExpect(jsonPath("$.nombreRendezVous").value(0))
                .andExpect(jsonPath("$.tauxPresencePourcent").value(0.0));

        // Le journal d'accès doit au moins contenir le LOGIN_SUCCESS qu'on vient d'effectuer
        mockMvc.perform(get("/api/v1/admin/journaux-acces")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(jsonPath("$.content[0].typeEvenement").value("LOGIN_SUCCESS"))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    @DisplayName("OWASP : Robustesse du mot de passe, changement de mot de passe et révocation de l'ancien JWT")
    void shouldEnforcePasswordComplexityAndRevokeOldJwtOnPasswordChange() throws Exception {
        String adminToken = loginAndExtractToken(ADMIN_PHONE, ADMIN_PASSWORD);

        // Mot de passe faible (sans majuscule ni lettre) → 400 VALIDATION_ERROR
        ChangePasswordRequest weakReq = new ChangePasswordRequest(ADMIN_PASSWORD, "12345678");
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(weakReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.nouveauMotDePasse").exists());

        // Changement valide → 204 No Content
        ChangePasswordRequest strongReq = new ChangePasswordRequest(ADMIN_PASSWORD, "NouveauPass@2026");
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(strongReq)))
                .andExpect(status().isNoContent());

        // L'ancien JWT doit être immédiatement révoqué (401)
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isUnauthorized());

        // L'ancien mot de passe échoue (401) et le nouveau permet de se reconnecter (200)
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new LoginRequest(ADMIN_PHONE, ADMIN_PASSWORD))))
                .andExpect(status().isUnauthorized());

        String newToken = loginAndExtractToken(ADMIN_PHONE, "NouveauPass@2026");
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + newToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.doitChangerMotDePasse").value(false));
    }

    private String loginAndExtractToken(String identifiant, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new LoginRequest(identifiant, password))))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode json = jsonMapper.readTree(result.getResponse().getContentAsString());
        return json.get("accessToken").asString();
    }

    private Long createCsps(String adminToken, String nom, String localite) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/admin/csps")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new CspsRequest(nom, localite))))
                .andExpect(status().isCreated())
                .andReturn();

        return jsonMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }
}