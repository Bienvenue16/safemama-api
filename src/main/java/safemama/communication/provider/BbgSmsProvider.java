package safemama.communication.provider;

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
 * Connecteur SMS de secours : BBG SMS (PAT-03 / ADM-06 / ENF-35).
 * Automatiquement sollicité par CommunicationGatewayService dès qu'Orange SMS échoue.
 */
@Component
public class BbgSmsProvider implements SmsProvider {

    private static final Logger log = LoggerFactory.getLogger(BbgSmsProvider.class);

    private final CommunicationProperties properties;
    private final RestClient restClient;
    private final AtomicBoolean panneSimulee = new AtomicBoolean(false);

    public BbgSmsProvider(CommunicationProperties properties, RestClient communicationRestClient) {
        this.properties = properties;
        this.restClient = communicationRestClient;
    }

    @Override
    public FournisseurCommunication getFournisseur() {
        return FournisseurCommunication.BBG_SMS;
    }

    @Override
    public boolean isSecours() {
        return true;
    }

    @Override
    public int getPriorite() {
        return 2;
    }

    @Override
    public boolean isActif() {
        return properties.bbg() == null || properties.bbg().enabled();
    }

    @Override
    public void setPanneSimulee(boolean simulerPanne) {
        if (properties.isLiveMode()) {
            throw new BusinessException("La simulation de panne BBG SMS est interdite en mode production (live)");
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
                        FournisseurCommunication.BBG_SMS,
                        "Passerelle de secours BBG SMS indisponible (panne simulée)",
                        true
                );
            }
            String ref = "SIM-BBG-" + UUID.randomUUID().toString().substring(0, 8);
            log.info("[MOCK BBG_SMS] Envoi secours simulé -> expediteur={} | ref={} | longueur={} car.",
                    expediteur, ref, contenu.length());
            return new ProviderSendResult(FournisseurCommunication.BBG_SMS, ref, true);
        }

        var cfg = properties.bbg();
        if (cfg == null || cfg.baseUrl() == null || cfg.baseUrl().isBlank()
                || cfg.apiKey() == null || cfg.apiKey().isBlank()) {
            throw new ProviderCommunicationException(
                    FournisseurCommunication.BBG_SMS,
                    "Configuration BBG SMS incomplète (baseUrl ou apiKey manquant)",
                    false
            );
        }

        try {
            Map<String, Object> payload = Map.of(
                    "sender", expediteur,
                    "recipient", numeroDestinataire,
                    "message", contenu
            );

            String base = cfg.baseUrl().endsWith("/")
                    ? cfg.baseUrl().substring(0, cfg.baseUrl().length() - 1)
                    : cfg.baseUrl();
            JsonNode response = restClient.post()
                    .uri(base + "/messages")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + cfg.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(JsonNode.class);

            String ref = (response != null && !response.path("id").isMissingNode())
                    ? response.path("id").asString()
                    : "BBG-" + UUID.randomUUID().toString().substring(0, 8);

            return new ProviderSendResult(FournisseurCommunication.BBG_SMS, ref, true);
        } catch (RestClientException ex) {
            throw new ProviderCommunicationException(
                    FournisseurCommunication.BBG_SMS,
                    "Erreur d'appel API BBG SMS : " + ex.getMessage(),
                    true,
                    ex
            );
        }
    }
}
