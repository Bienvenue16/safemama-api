package safemama.communication.provider;

import safemama.communication.entity.FournisseurCommunication;

/**
 * Interface commune des fournisseurs d'appels vocaux automatisés (pattern Stratégie — ENF-35).
 * Permet de remplacer Plivo par un autre fournisseur vocal sans impacter la logique métier.
 */
public interface VoiceCallProvider {

    /** Identifiant du fournisseur vocal. */
    FournisseurCommunication getFournisseur();

    /** Indique si le fournisseur vocal est activé. */
    boolean isActif();

    /**
     * Déclenche un appel vocal automatisé vers la patiente ou l'accompagnant.
     * Lève ProviderCommunicationException en cas d'indisponibilité ou d'erreur API.
     */
    ProviderSendResult lancerAppelVocal(String numeroDestinataire, String scriptVocal, Long rappelId);
}
