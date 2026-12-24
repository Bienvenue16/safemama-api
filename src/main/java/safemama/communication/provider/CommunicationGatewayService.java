package safemama.communication.provider;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import safemama.communication.entity.FournisseurCommunication;
import safemama.communication.entity.IncidentFournisseur;
import safemama.communication.exception.ProviderCommunicationException;
import safemama.communication.repository.IncidentFournisseurRepository;

/**
 * Routeur de passerelles télécom avec basculement automatique (failover) :
 * - Pour les SMS : tente d'abord le fournisseur principal (Orange SMS), puis bascule
 *   automatiquement vers le fournisseur de secours (BBG SMS) en enregistrant l'incident (ADM-06 / ENF-19).
 * - Pour les appels vocaux : délègue à l'implémentation active de VoiceCallProvider (Plivo).
 *
 * Grâce aux interfaces SmsProvider et VoiceCallProvider (ENF-35), remplacer ou ajouter un fournisseur
 * ne demande aucune refonte de ce routeur ni de l'orchestrateur métier.
 */
@Service
public class CommunicationGatewayService {

    private static final Logger log = LoggerFactory.getLogger(CommunicationGatewayService.class);

    private final List<SmsProvider> smsProviders;
    private final List<VoiceCallProvider> voiceCallProviders;
    private final IncidentFournisseurRepository incidentRepository;

    public CommunicationGatewayService(
            List<SmsProvider> smsProviders,
            List<VoiceCallProvider> voiceCallProviders,
            IncidentFournisseurRepository incidentRepository
    ) {
        this.smsProviders = smsProviders.stream()
                .sorted(Comparator.comparingInt(SmsProvider::getPriorite))
                .toList();
        this.voiceCallProviders = voiceCallProviders;
        this.incidentRepository = incidentRepository;
    }

    /**
     * Envoie un SMS en essayant les fournisseurs par ordre de priorité (Orange SMS -> BBG SMS).
     * Trace tout incident principal dans incidents_fournisseurs pour visibilité admin (ADM-06).
     */
    public ProviderSendResult envoyerSmsAvecSecours(Long rappelId, String numeroDestinataire, String expediteur, String contenu) {
        List<SmsProvider> actifs = smsProviders.stream().filter(SmsProvider::isActif).toList();
        if (actifs.isEmpty()) {
            throw new ProviderCommunicationException(
                    FournisseurCommunication.ORANGE_SMS,
                    "Aucun fournisseur SMS actif configuré",
                    false
            );
        }

        ProviderCommunicationException erreurPrincipal = null;
        for (SmsProvider provider : actifs) {
            try {
                ProviderSendResult result = provider.envoyerSms(numeroDestinataire, expediteur, contenu);
                boolean bascule = erreurPrincipal != null || provider.isSecours();

                if (erreurPrincipal != null) {
                    // Le fournisseur principal a échoué mais le secours (BBG SMS) a réussi
                    enregistrerIncident(
                            erreurPrincipal.getFournisseur(),
                            provider.getFournisseur(),
                            rappelId,
                            true,
                            erreurPrincipal.getMessage()
                    );
                    log.warn("Basculement SMS réussi : {} -> {} pour le rappel {}",
                            erreurPrincipal.getFournisseur(), provider.getFournisseur(), rappelId);
                }
                return new ProviderSendResult(result.fournisseur(), result.referenceExterne(), bascule);
            } catch (ProviderCommunicationException ex) {
                log.warn("Échec du fournisseur SMS {} pour le rappel {} : {}",
                        provider.getFournisseur(), rappelId, ex.getMessage());
                if (erreurPrincipal == null) {
                    erreurPrincipal = ex;
                } else {
                    // Échec également sur le fournisseur de secours -> incident non compensé
                    enregistrerIncident(
                            erreurPrincipal.getFournisseur(),
                            provider.getFournisseur(),
                            rappelId,
                            false,
                            erreurPrincipal.getMessage() + " | Secours échoué : " + ex.getMessage()
                    );
                    throw new ProviderCommunicationException(
                            provider.getFournisseur(),
                            "Échec sur tous les fournisseurs SMS (" + erreurPrincipal.getFournisseur()
                                    + " et secours " + provider.getFournisseur() + ") : " + ex.getMessage(),
                            erreurPrincipal.isRetryable() || ex.isRetryable(),
                            ex
                    );
                }
            }
        }

        // Un seul fournisseur configuré et en panne
        enregistrerIncident(
                erreurPrincipal.getFournisseur(),
                null,
                rappelId,
                false,
                erreurPrincipal.getMessage()
        );
        throw erreurPrincipal;
    }

    /**
     * Lance un appel vocal via le fournisseur vocal actif (Plivo).
     */
    public ProviderSendResult lancerAppelVocal(Long rappelId, String numeroDestinataire, String scriptVocal) {
        VoiceCallProvider provider = voiceCallProviders.stream()
                .filter(VoiceCallProvider::isActif)
                .findFirst()
                .orElseThrow(() -> new ProviderCommunicationException(
                        FournisseurCommunication.PLIVO_VOICE,
                        "Aucun fournisseur vocal actif configuré",
                        false
                ));

        try {
            return provider.lancerAppelVocal(numeroDestinataire, scriptVocal, rappelId);
        } catch (ProviderCommunicationException ex) {
            enregistrerIncident(provider.getFournisseur(), null, rappelId, false, ex.getMessage());
            throw ex;
        }
    }

    private void enregistrerIncident(
            FournisseurCommunication principal,
            FournisseurCommunication secours,
            Long rappelId,
            boolean basculementReussi,
            String messageErreur
    ) {
        String safeMessage = (messageErreur != null && messageErreur.length() > 500)
                ? messageErreur.substring(0, 497) + "..."
                : (messageErreur != null ? messageErreur : "Erreur fournisseur inconnue");

        IncidentFournisseur incident = IncidentFournisseur.builder()
                .fournisseurPrincipal(principal)
                .fournisseurSecours(secours)
                .rappelId(rappelId)
                .basculementReussi(basculementReussi)
                .messageErreur(safeMessage)
                .resolu(false)
                .dateIncident(Instant.now())
                .build();
        incidentRepository.save(incident);
    }
}
