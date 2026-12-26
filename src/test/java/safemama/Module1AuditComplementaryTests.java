package safemama;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import safemama.admin.dto.CreateCompteRequest;
import safemama.admin.dto.CspsRequest;
import safemama.admin.dto.RegleCalendrierRequest;
import safemama.admin.dto.UpdateCompteRequest;
import safemama.admin.entity.Csps;
import safemama.admin.entity.RegleCalendrier;
import safemama.admin.repository.CspsRepository;
import safemama.admin.repository.RegleCalendrierRepository;
import safemama.security.dto.LoginRequest;
import safemama.security.entity.Role;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.JournalAccesRepository;
import safemama.security.repository.UtilisateurRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests complémentaires issus de l'audit technique du Module 1 :
 * - Expiration et falsification de JWT
 * - Réinitialisation du compteur d'échecs et expiration du verrouillage
 * - Réactivation et modification de comptes et CSPS (avec détection de doublons + contrainte SQL)
 * - RBAC pour PATIENTE et ASC, prévol CORS, filtres/pagination du journal d'accès
 * - Unicité en base et mises à jour concurrentes des règles du calendrier
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Module1AuditComplementaryTests {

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

    @Autowired
    private JwtEncoder jwtEncoder;

    private Utilisateur adminUser;

    @BeforeEach
    void setUp() {
        journalAccesRepository.deleteAll();
        regleCalendrierRepository.findAll().stream()
                .filter(r -> r.getVersion() > 1)
                .forEach(regleCalendrierRepository::delete);
        regleCalendrierRepository.findAll().stream()
                .filter(r -> r.getVersion() == 1)
                .findFirst()
                .ifPresent(v1 -> {
                    v1.setActif(true);
                    regleCalendrierRepository.saveAndFlush(v1);
                });
        utilisateurRepository.deleteAll();
        cspsRepository.deleteAll();

        adminUser = utilisateurRepository.save(Utilisateur.builder()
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
    @DisplayName("Audit 4.1 : Rejet d'un JWT expiré et d'un JWT falsifié (401)")
    void shouldRejectExpiredAndTamperedJwt() throws Exception {
        // 1. JWT expiré (date d'expiration dans le passé)
        Instant past = Instant.now().minus(10, ChronoUnit.MINUTES);
        JwtClaimsSet expiredClaims = JwtClaimsSet.builder()
                .issuer("safemama-api")
                .issuedAt(past.minus(5, ChronoUnit.MINUTES))
                .expiresAt(past)
                .subject(adminUser.getId().toString())
                .claim("phone", ADMIN_PHONE)
                .claim("role", Role.ADMIN.name())
                .claim("tv", adminUser.getTokenVersion())
                .build();
        String expiredToken = jwtEncoder.encode(
                JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), expiredClaims)
        ).getTokenValue();

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        // 2. JWT falsifié (altération au milieu de la signature — pas le dernier caractère qui porte 2 bits de padding Base64URL)
        String validToken = loginAndExtractToken(ADMIN_PHONE, ADMIN_PASSWORD);
        int sigIndex = validToken.length() - 5;
        char targetChar = validToken.charAt(sigIndex);
        char alteredChar = (targetChar == 'A') ? 'Z' : 'A';
        String tamperedToken = validToken.substring(0, sigIndex) + alteredChar + validToken.substring(sigIndex + 1);

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tamperedToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("Audit 4.2 : Réinitialisation du compteur d'échecs après une connexion réussie")
    void shouldResetFailedAttemptsAfterSuccessfulLogin() throws Exception {
        String badBody = jsonMapper.writeValueAsString(new LoginRequest(ADMIN_PHONE, "FauxMdp123"));

        // 3 échecs consécutifs
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(badBody))
                    .andExpect(status().isUnauthorized());
        }

        // 1 connexion réussie → remet le compteur à 0
        loginAndExtractToken(ADMIN_PHONE, ADMIN_PASSWORD);

        // 3 nouveaux échecs : le compte ne doit PAS être bloqué (seuil = 5)
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(badBody))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }
    }

    @Test
    @DisplayName("Audit 4.3 : Reconnexion autorisée une fois la durée de verrouillage expirée")
    void shouldAllowLoginAfterLockoutExpiration() throws Exception {
        String badBody = jsonMapper.writeValueAsString(new LoginRequest(ADMIN_PHONE, "FauxMdp123"));
        for (int i = 0; i < 4; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(badBody))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badBody))
                .andExpect(status().isTooManyRequests());

        // Simule l'expiration du verrouillage temporaire
        Utilisateur locked = utilisateurRepository.findById(adminUser.getId()).orElseThrow();
        locked.setBloqueJusqua(Instant.now().minusSeconds(5));
        utilisateurRepository.saveAndFlush(locked);

        // La connexion doit de nouveau réussir
        String token = loginAndExtractToken(ADMIN_PHONE, ADMIN_PASSWORD);
        assertThat(token).isNotBlank();

        Utilisateur unlocked = utilisateurRepository.findById(adminUser.getId()).orElseThrow();
        assertThat(unlocked.getBloqueJusqua()).isNull();
        assertThat(unlocked.getTentativesEchec()).isZero();
    }

    @Test
    @DisplayName("Audit 4.4 : Réactivation d'un compte désactivé et restauration de son accès")
    void shouldReactivateAccountAndRestoreAccess() throws Exception {
        String adminToken = loginAndExtractToken(ADMIN_PHONE, ADMIN_PASSWORD);
        Long cspsId = createCsps(adminToken, "CSPS Kossodo", "Ouagadougou");
        Long agentId = createAccount(adminToken, "Kaboré", "Salimata", "70223344",
                "salimata@csps.bf", "AgentPass@2026", Role.AGENT_SANTE, "Infirmière", null, cspsId);

        // Désactivation → login refusé (403)
        mockMvc.perform(patch("/api/v1/admin/comptes/{id}/desactiver", agentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actif").value(false));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new LoginRequest("70223344", "AgentPass@2026"))))
                .andExpect(status().isForbidden());

        // Réactivation → accès restauré (200)
        mockMvc.perform(patch("/api/v1/admin/comptes/{id}/reactiver", agentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actif").value(true));

        // Double réactivation refusée (400)
        mockMvc.perform(patch("/api/v1/admin/comptes/{id}/reactiver", agentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest());

        String agentToken = loginAndExtractToken("70223344", "AgentPass@2026");
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actif").value(true));
    }

    @Test
    @DisplayName("Audit 4.5 : Modification d'un compte et détection des doublons téléphone/e-mail (409)")
    void shouldUpdateAccountAndDetectDuplicates() throws Exception {
        String adminToken = loginAndExtractToken(ADMIN_PHONE, ADMIN_PASSWORD);
        Long cspsId = createCsps(adminToken, "CSPS Bogodogo", "Ouagadougou");

        Long agent1Id = createAccount(adminToken, "Sawadogo", "Mariam", "70334455",
                "mariam@csps.bf", "AgentPass@2026", Role.AGENT_SANTE, "Sage-femme", null, cspsId);
        createAccount(adminToken, "Traoré", "Issa", "70445566",
                "issa@csps.bf", "AgentPass@2026", Role.AGENT_SANTE, "Infirmier", null, cspsId);

        // Modification valide en conservant son propre numéro
        UpdateCompteRequest validUpdate = new UpdateCompteRequest(
                "Sawadogo-Kone", "Mariam", "70334455", "mariam.kone@csps.bf",
                "Sage-femme chef", null, cspsId
        );
        mockMvc.perform(put("/api/v1/admin/comptes/{id}", agent1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(validUpdate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nom").value("Sawadogo-Kone"))
                .andExpect(jsonPath("$.fonction").value("Sage-femme chef"));

        // Doublon sur le numéro de l'autre agent → 409
        UpdateCompteRequest phoneDuplicate = new UpdateCompteRequest(
                "Sawadogo-Kone", "Mariam", "70445566", "mariam.kone@csps.bf",
                "Sage-femme chef", null, cspsId
        );
        mockMvc.perform(put("/api/v1/admin/comptes/{id}", agent1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(phoneDuplicate)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Numéro déjà utilisé"));

        // Doublon sur l'e-mail de l'autre agent (insensible à la casse) → 409
        UpdateCompteRequest emailDuplicate = new UpdateCompteRequest(
                "Sawadogo-Kone", "Mariam", "70334455", "ISSA@CSPS.BF",
                "Sage-femme chef", null, cspsId
        );
        mockMvc.perform(put("/api/v1/admin/comptes/{id}", agent1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(emailDuplicate)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Adresse e-mail déjà utilisée"));
    }

    @Test
    @DisplayName("Audit 4.6 & Point B : Modification, réactivation et contrainte SQL insensible à la casse sur CSPS")
    void shouldUpdateReactivateCspsAndEnforceDatabaseCaseInsensitiveUniqueness() throws Exception {
        String adminToken = loginAndExtractToken(ADMIN_PHONE, ADMIN_PASSWORD);
        Long csps1Id = createCsps(adminToken, "CSPS Tanghin", "Ouagadougou");
        createCsps(adminToken, "CSPS Goughin", "Ouagadougou");

        // Modification valide
        mockMvc.perform(put("/api/v1/admin/csps/{id}", csps1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new CspsRequest("CSPS Tanghin Nord", "Ouagadougou"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nom").value("CSPS Tanghin Nord"));

        // Modification vers un doublon existant (casse différente) → 409
        mockMvc.perform(put("/api/v1/admin/csps/{id}", csps1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new CspsRequest("csps goughin", "OUAGADOUGOU"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));

        // Désactivation puis réactivation
        mockMvc.perform(patch("/api/v1/admin/csps/{id}/desactiver", csps1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actif").value(false));

        mockMvc.perform(patch("/api/v1/admin/csps/{id}/reactiver", csps1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actif").value(true));

        // Preuve directe au niveau SQL (Point B) : insertion directe contournant le service rejetée par la BDD
        assertThatThrownBy(() -> cspsRepository.saveAndFlush(Csps.builder()
                .nom("  csps tanghin nord  ")
                .localite("  OUAGADOUGOU  ")
                .actif(true)
                .build()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Audit 4.7 : Refus d'accès aux routes administratives (403) pour les rôles PATIENTE et ASC")
    void shouldDenyAdminRoutesForPatienteAndAsc() throws Exception {
        String adminToken = loginAndExtractToken(ADMIN_PHONE, ADMIN_PASSWORD);
        Long cspsId = createCsps(adminToken, "CSPS Ziniaré", "Ziniaré");

        createAccount(adminToken, "Compaoré", "Bintou", "70556677",
                null, "PatientePass@2026", Role.PATIENTE, null, "Ziniaré Centre", cspsId);
        createAccount(adminToken, "Ouattara", "Moussa", "70667788",
                "moussa@asc.bf", "AscPass@2026", Role.ASC, "ASC", "Village Koubri", cspsId);

        String patienteToken = loginAndExtractToken("70556677", "PatientePass@2026");
        String ascToken = loginAndExtractToken("70667788", "AscPass@2026");

        mockMvc.perform(get("/api/v1/admin/csps")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + patienteToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/admin/comptes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ascToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    @DisplayName("Audit 4.8 : Requête prévol CORS autorisée pour localhost:4200 et refusée pour une origine inconnue")
    void shouldHandleCorsPreflightProperly() throws Exception {
        mockMvc.perform(options("/api/v1/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://localhost:4200")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Content-Type,Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4200"));

        mockMvc.perform(options("/api/v1/auth/login")
                        .header(HttpHeaders.ORIGIN, "https://origine-non-autorisee.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    @DisplayName("Audit 4.9 : Filtres par utilisateur et pagination du journal des accès")
    void shouldFilterAndPaginateAuditLogs() throws Exception {
        String adminToken = loginAndExtractToken(ADMIN_PHONE, ADMIN_PASSWORD);
        Long cspsId = createCsps(adminToken, "CSPS Bobo", "Bobo-Dioulasso");
        Long agentId = createAccount(adminToken, "Sanou", "Rasmata", "70778899",
                "rasmata@csps.bf", "AgentPass@2026", Role.AGENT_SANTE, "Sage-femme", null, cspsId);

        // L'agent se connecte puis se déconnecte → génère 2 événements pour agentId
        String agentToken = loginAndExtractToken("70778899", "AgentPass@2026");
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + agentToken))
                .andExpect(status().isNoContent());

        // Pagination globale : taille 2
        mockMvc.perform(get("/api/v1/admin/journaux-acces")
                        .param("page", "0")
                        .param("size", "2")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.page.size").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(5));

        // Filtre par utilisateurId = agentId → exactement 2 événements (LOGOUT puis LOGIN_SUCCESS)
        mockMvc.perform(get("/api/v1/admin/journaux-acces")
                        .param("utilisateurId", agentId.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].utilisateurId").value(agentId))
                .andExpect(jsonPath("$.content[0].typeEvenement").value("LOGOUT"))
                .andExpect(jsonPath("$.content[1].typeEvenement").value("LOGIN_SUCCESS"));
    }

    @Test
    @DisplayName("Audit 4.10 & Point A : Contrainte SQL et mises à jour concurrentes des règles du calendrier")
    void shouldEnforceSingleActiveCalendarRuleInDatabaseAndUnderConcurrency() throws Exception {
        // 1. Preuve directe de la contrainte SQL (Point A) : impossible d'insérer 2 règles actives en base
        assertThatThrownBy(() -> regleCalendrierRepository.saveAndFlush(RegleCalendrier.builder()
                .version(99)
                .nombreCpn(8)
                .nombreCpnCles(4)
                .intervalleCpnJours(45)
                .intervalleCpnCleJours(75)
                .delaiRattrapageMemeMoisJours(7)
                .delaiRattrapageHorsMoisJours(14)
                .seuilAlerteRetardJours(21)
                .description("Doublon actif illégal")
                .actif(true)
                .build()))
                .isInstanceOf(DataIntegrityViolationException.class);

        // 2. Mises à jour concurrentes via l'API HTTP
        String adminToken = loginAndExtractToken(ADMIN_PHONE, ADMIN_PASSWORD);
        int threads = 4;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            final int delai = 8 + i;
            futures.add(executor.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                RegleCalendrierRequest req = new RegleCalendrierRequest(
                        8, 4, 45, 75, delai, 14, 21, "Concurrence #" + delai
                );
                MvcResult res = mockMvc.perform(put("/api/v1/admin/regles-calendrier")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(jsonMapper.writeValueAsString(req)))
                        .andReturn();
                return res.getResponse().getStatus();
            }));
        }

        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        int successCount = 0;
        for (Future<Integer> future : futures) {
            int httpStatus = future.get(10, TimeUnit.SECONDS);
            // Chaque thread doit soit réussir (200), soit recevoir un conflit propre (409), jamais 500
            assertThat(httpStatus).isIn(200, 409);
            if (httpStatus == 200) {
                successCount++;
            }
        }
        executor.shutdownNow();

        assertThat(successCount).isGreaterThanOrEqualTo(1);
        long activeCount = regleCalendrierRepository.findAll().stream()
                .filter(r -> r.isActif())
                .count();
        assertThat(activeCount).isEqualTo(1L);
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

    private Long createAccount(
            String adminToken,
            String nom,
            String prenom,
            String phone,
            String email,
            String password,
            Role role,
            String fonction,
            String village,
            Long cspsId
    ) throws Exception {
        CreateCompteRequest req = new CreateCompteRequest(
                nom, prenom, phone, email, password, role, fonction, village, cspsId
        );
        MvcResult res = mockMvc.perform(post("/api/v1/admin/comptes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        return jsonMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }
}
