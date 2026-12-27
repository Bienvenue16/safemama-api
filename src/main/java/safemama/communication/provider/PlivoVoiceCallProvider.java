package safemama.communication.provider;

import java.nio.charset.StandardCharsets;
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
 * Connecteur d'appels vocaux automatisés : API Plivo Voice (PAT-04 / ACC-01 / ENF-35).
 * - En mode "live" (prod) : lance un appel via POST /v1/Account/{auth_id}/Call/ avec authentification Basic.
 * - En mode "mock" (dev/test) : simule le déclenchement d'appel sans frais télécom.
 */
@Component
public class PlivoVoiceCallProvider implements VoiceCallProvider {

    private static final Logger log = LoggerFactory.getLogger(PlivoVoiceCallProvider.class);

    private final CommunicationProperties properties;
    private final RestClient restClient;
    private final AtomicBoolean panneSimulee = new AtomicBoolean(false);

    public PlivoVoiceCallProvider(CommunicationProperties properties, RestClient communicationRestClient) {
        this.properties = properties;
        this.restClient = communicationRestClient;
    }

    @Override
    public FournisseurCommunication getFournisseur() {
        return FournisseurCommunication.PLIVO_VOICE;
    }

    @Override
    public boolean isActif() {
        return properties.plivo() == null || properties.plivo().enabled();
    }

    @Override
    public void setPanneSimulee(boolean simulerPanne) {
        if (properties.isLiveMode()) {
            throw new BusinessException("La simulation de panne Plivo est interdite en mode production (live)");
        }
        this.panneSimulee.set(simulerPanne);
    }

    @Override
    public boolean isPanneSimulee() {
        return !properties.isLiveMode() && panneSimulee.get();
    }

    @Override
    public ProviderSendResult lancerAppelVocal(String numeroDestinataire, String scriptVocal, Long rappelId) {
        if (!properties.isLiveMode()) {
            if (panneSimulee.get()) {
                throw new ProviderCommunicationException(
                        FournisseurCommunication.PLIVO_VOICE,
                        "Fournisseur vocal Plivo indisponible (panne simulée)",
                        true
                );
            }
            String ref = "SIM-PLIVO-" + UUID.randomUUID().toString().substring(0, 8);
            log.info("[MOCK PLIVO_VOICE] Appel vocal simulé -> rappelId={} | ref={}", rappelId, ref);
            return new ProviderSendResult(FournisseurCommunication.PLIVO_VOICE, ref, false);
        }

        var cfg = properties.plivo();
        if (cfg == null || cfg.baseUrl() == null || cfg.baseUrl().isBlank()
                || cfg.authId() == null || cfg.authId().isBlank()
                || cfg.authToken() == null || cfg.authToken().isBlank()
                || cfg.fromNumber() == null || cfg.fromNumber().isBlank()
                || cfg.answerUrl() == null || cfg.answerUrl().isBlank()) {
            throw new ProviderCommunicationException(
                    FournisseurCommunication.PLIVO_VOICE,
                    "Configuration Plivo incomplète (authId, authToken, fromNumber ou answerUrl manquant)",
                    false
            );
        }

        try {
            String basicAuth = Base64.getEncoder().encodeToString(
                    (cfg.authId() + ":" + cfg.authToken()).getBytes(StandardCharsets.UTF_8)
            );
            String base = cfg.baseUrl().endsWith("/")
                    ? cfg.baseUrl().substring(0, cfg.baseUrl().length() - 1)
                    : cfg.baseUrl();
            String endpoint = base + "/Account/" + cfg.authId() + "/Call/";
            String answerUrlAvecId = cfg.answerUrl() + (cfg.answerUrl().contains("?") ? "&" : "?") + "rappelId=" + rappelId;

            Map<String, Object> payload = Map.of(
                    "from", cfg.fromNumber(),
                    "to", numeroDestinataire,
                    "answer_url", answerUrlAvecId,
                    "answer_method", "POST"
            );

            JsonNode response = restClient.post()
                    .uri(endpoint)
                    .header(HttpHeaders.AUTHORIZATION, "Basic " + basicAuth)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(JsonNode.class);

            String ref = (response != null && !response.path("request_uuid").isMissingNode())
                    ? response.path("request_uuid").asString()
                    : "PLIVO-" + UUID.randomUUID().toString().substring(0, 8);

            return new ProviderSendResult(FournisseurCommunication.PLIVO_VOICE, ref, false);
        } catch (RestClientException ex) {
            throw new ProviderCommunicationException(
                    FournisseurCommunication.PLIVO_VOICE,
                    "Erreur d'appel API Plivo : " + ex.getMessage(),
                    true,
                    ex
            );
        }
    }
}
