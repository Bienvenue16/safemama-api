package safemama.communication.provider;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import safemama.common.exception.BusinessException;
import safemama.communication.config.CommunicationProperties;
import safemama.communication.entity.FournisseurCommunication;
import safemama.communication.exception.ProviderCommunicationException;
import tools.jackson.databind.JsonNode;

/**
 * Connecteur principal SMS : API Orange SMS Africa / Burkina Faso (PAT-03 / ENF-35).
 * - En mode "live" (prod) : authentification OAuth2 client_credentials puis appel REST Orange SMS.
 * - En mode "mock" (dev/test) : simule l'envoi sans coût télécom et permet de simuler une panne
 *   pour démontrer le basculement automatique vers BBG SMS.
 */
@Component
public class OrangeSmsProvider implements SmsProvider {

    private static final Logger log = LoggerFactory.getLogger(OrangeSmsProvider.class);

    private final CommunicationProperties properties;
    private final RestClient restClient;
    private final AtomicBoolean panneSimulee = new AtomicBoolean(false);

    // Cache simple du jeton OAuth2 Orange pour éviter une demande de token à chaque SMS
    private volatile String cachedAccessToken;
    private volatile Instant tokenExpiresAt = Instant.EPOCH;

    public OrangeSmsProvider(CommunicationProperties properties, RestClient communicationRestClient) {
        this.properties = properties;
        this.restClient = communicationRestClient;
    }

    @Override
    public FournisseurCommunication getFournisseur() {
        return FournisseurCommunication.ORANGE_SMS;
    }

    @Override
    public boolean isSecours() {
        return false;
    }

    @Override
    public int getPriorite() {
        return 1;
    }

    @Override
    public boolean isActif() {
        return properties.orange() == null || properties.orange().enabled();
    }

    /**
     * Active ou désactive une panne simulée (strictement réservé au mode mock en dev/test).
     */
    @Override
    public void setPanneSimulee(boolean simulerPanne) {
        if (properties.isLiveMode()) {
            throw new BusinessException("La simulation de panne Orange SMS est interdite en mode production (live)");
        }
        this.panneSimulee.set(simulerPanne);
    }

    @Override
    public boolean isPanneSimulee() {
        return !properties.isLiveMode() && panneSimulee.get();
    }

    @Override
    public ProviderSendResult envoyerSms(String numeroDestinataire, String expediteur, String contenu) {
        if (!properties.isLiveMode()) {
            if (panneSimulee.get()) {
                throw new ProviderCommunicationException(
                        FournisseurCommunication.ORANGE_SMS,
                        "Passerelle Orange SMS temporairement indisponible (panne simulée)",
                        true
                );
            }
            String ref = "SIM-ORANGE-" + UUID.randomUUID().toString().substring(0, 8);
            log.info("[MOCK ORANGE_SMS] Envoi simulé -> expediteur={} | ref={} | longueur={} car.",
                    expediteur, ref, contenu.length());
            return new ProviderSendResult(FournisseurCommunication.ORANGE_SMS, ref, false);
        }

        return envoyerViaApiOrange(numeroDestinataire, expediteur, contenu);
    }

    private ProviderSendResult envoyerViaApiOrange(String numeroDestinataire, String expediteur, String contenu) {
        var cfg = properties.orange();
        if (cfg == null || cfg.baseUrl() == null || cfg.baseUrl().isBlank()
                || cfg.oauthTokenUrl() == null || cfg.oauthTokenUrl().isBlank()
                || cfg.clientId() == null || cfg.clientId().isBlank()
                || cfg.clientSecret() == null || cfg.clientSecret().isBlank()
                || cfg.senderAddress() == null || cfg.senderAddress().isBlank()) {
            throw new ProviderCommunicationException(
                    FournisseurCommunication.ORANGE_SMS,
                    "Configuration Orange SMS incomplète (clientId, clientSecret ou senderAddress manquant)",
                    false
            );
        }

        try {
            String accessToken = obtenirJetonOAuth2(cfg);
            String base = cfg.baseUrl().endsWith("/")
                    ? cfg.baseUrl().substring(0, cfg.baseUrl().length() - 1)
                    : cfg.baseUrl();
            String uriTemplate = base + "/smsmessaging/v1/outbound/{senderAddress}/requests";

            Map<String, Object> body = Map.of(
                    "outboundSMSMessageRequest", Map.of(
                            "address", "tel:" + numeroDestinataire,
                            "senderAddress", cfg.senderAddress(),
                            "senderName", expediteur,
                            "outboundSMSTextMessage", Map.of("message", contenu)
                    )
            );

            // Gabarit URI Spring : encode proprement {senderAddress} une seule fois (sans double-encodage %25)
            JsonNode response = restClient.post()
                    .uri(uriTemplate, cfg.senderAddress())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);

            String reference = extraireReferenceOrange(response);
            return new ProviderSendResult(FournisseurCommunication.ORANGE_SMS, reference, false);
        } catch (RestClientException ex) {
            throw new ProviderCommunicationException(
                    FournisseurCommunication.ORANGE_SMS,
                    "Erreur d'appel API Orange SMS : " + ex.getMessage(),
                    true,
                    ex
            );
        }
    }

    private synchronized String obtenirJetonOAuth2(CommunicationProperties.OrangeSmsProperties cfg) {
        if (cachedAccessToken != null && Instant.now().isBefore(tokenExpiresAt.minusSeconds(60))) {
            return cachedAccessToken;
        }

        String basicCredentials = Base64.getEncoder().encodeToString(
                (cfg.clientId() + ":" + cfg.clientSecret()).getBytes(StandardCharsets.UTF_8)
        );

        JsonNode tokenResponse = restClient.post()
                .uri(cfg.oauthTokenUrl())
                .header(HttpHeaders.AUTHORIZATION, "Basic " + basicCredentials)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body("grant_type=client_credentials")
                .retrieve()
                .body(JsonNode.class);

        if (tokenResponse == null || tokenResponse.path("access_token").isMissingNode()) {
            throw new ProviderCommunicationException(
                    FournisseurCommunication.ORANGE_SMS,
                    "Impossible d'obtenir le jeton OAuth2 Orange SMS",
                    true
            );
        }

        this.cachedAccessToken = tokenResponse.path("access_token").asString();
        long expiresIn = tokenResponse.path("expires_in").asLong(3600);
        this.tokenExpiresAt = Instant.now().plusSeconds(expiresIn);
        return this.cachedAccessToken;
    }

    private String extraireReferenceOrange(JsonNode response) {
        if (response != null) {
            JsonNode resourceUrl = response.path("outboundSMSMessageRequest").path("resourceURL");
            if (!resourceUrl.isMissingNode() && !resourceUrl.asString().isBlank()) {
                String raw = resourceUrl.asString().trim();
                // Extrait l'identifiant final après "/requests/" si l'URL dépasse la colonne VARCHAR(120)
                int idx = raw.lastIndexOf("/requests/");
                String compact = (idx >= 0 && idx + 10 < raw.length()) ? raw.substring(idx + 10) : raw;
                return compact.length() <= 120 ? compact : compact.substring(0, 120);
            }
        }
        return "ORANGE-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
