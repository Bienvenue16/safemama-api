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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import safemama.admin.repository.CspsRepository;
import safemama.admin.repository.RegleCalendrierRepository;
import safemama.security.dto.LoginRequest;
import safemama.security.entity.Role;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.JournalAccesRepository;
import safemama.security.repository.UtilisateurRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests d'intégration : routes rejetées par Spring (route inconnue → 404,
 * verbe non autorisé sur une route existante → 405). La réponse est toujours
 * formatée ApiErrorResponse et ne fuit jamais un détail technique.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GlobalExceptionRoutingIntegrationTest {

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

    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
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

        utilisateurRepository.save(Utilisateur.builder()
                .nom("Zongo")
                .prenom("Admin")
                .numeroTelephone(ADMIN_PHONE)
                .email("admin@safemama.test")
                .motDePasseHash(passwordEncoder.encode(ADMIN_PASSWORD))
                .role(Role.ADMIN)
                .actif(true)
                .build());

        adminToken = loginAndExtractToken(ADMIN_PHONE, ADMIN_PASSWORD);
    }

    @Test
    @DisplayName("Route inconnue : 404 NOT_FOUND (pas de 500 INTERNAL_ERROR)")
    void shouldReturn404ForUnknownRoute() throws Exception {
        mockMvc.perform(get("/api/v1/n-existe-pas/route")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/api/v1/n-existe-pas/route"));
    }

    @Test
    @DisplayName("Verbe non autorisé sur une route existante : 405 METHOD_NOT_ALLOWED")
    void shouldReturn405ForUnsupportedMethod() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/comptes/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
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
}
