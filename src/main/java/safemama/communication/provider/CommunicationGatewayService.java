package safemama.communication.provider;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import safemama.communication.entity.FournisseurCommunication;
import safemama.communication.entity.IncidentFournisseur;
import safemama.communication.exception.ProviderCommunicationException;
import safemama.communication.repository.IncidentFournisseurRepository;

/**
 * Routeur de passerelles télécom avec basculement automatique (failover) sur N fournisseurs :
 * - Pour les SMS : tente les fournisseurs actifs par ordre de priorité (ex. Orange SMS puis BBG SMS,
 *   extensible à tout autre SmsProvider sans modification — ENF-35) et enregistre tout incident (ADM-06 / ENF-19).
 * - Pour les appels vocaux : délègue au VoiceCallProvider actif (Plivo).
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
     * Envoie un SMS en essayant tous les fournisseurs actifs par ordre de priorité (Orange -> BBG -> ...).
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

        List<ProviderCommunicationException> erreurs = new ArrayList<>();
        for (SmsProvider provider : actifs) {
            try {
                ProviderSendResult result = provider.envoyerSms(numeroDestinataire, expediteur, contenu);
                boolean bascule = !erreurs.isEmpty() || provider.isSecours();

                if (!erreurs.isEmpty()) {
                    ProviderCommunicationException premiereErreur = erreurs.getFirst();
                    enregistrerIncident(
                            premiereErreur.getFournisseur(),
                            provider.getFournisseur(),
                            rappelId,
                            true,
                            premiereErreur.getMessage()
                    );
                    log.warn("Basculement SMS réussi : {} -> {} pour le rappel {}",
                            premiereErreur.getFournisseur(), provider.getFournisseur(), rappelId);
                }
                return new ProviderSendResult(result.fournisseur(), result.referenceExterne(), bascule);
            } catch (ProviderCommunicationException ex) {
                log.warn("Échec du fournisseur SMS {} pour le rappel {} : {}",
                        provider.getFournisseur(), rappelId, ex.getMessage());
                erreurs.add(ex);
            }
        }

        // Tous les fournisseurs SMS actifs ont échoué
        ProviderCommunicationException premiere = erreurs.getFirst();
        ProviderCommunicationException derniere = erreurs.getLast();
        FournisseurCommunication secours = (erreurs.size() > 1) ? derniere.getFournisseur() : null;
        boolean retryable = erreurs.stream().anyMatch(ProviderCommunicationException::isRetryable);
        String detailErreurs = erreurs.stream()
                .map(e -> e.getFournisseur() + ": " + e.getMessage())
                .collect(Collectors.joining(" | "));

        enregistrerIncident(premiere.getFournisseur(), secours, rappelId, false, detailErreurs);

        throw new ProviderCommunicationException(
                derniere.getFournisseur(),
                "Échec sur tous les fournisseurs SMS (" + detailErreurs + ")",
                retryable,
                derniere
        );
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
