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

    /** Indique si une panne est simulée sur ce fournisseur (uniquement en mode dev/test). */
    default boolean isPanneSimulee() {
        return false;
    }

    /** Active ou désactive une panne simulée (réservé au mode mock). */
    default void setPanneSimulee(boolean simulerPanne) {
        throw new UnsupportedOperationException("Simulation de panne non supportée par " + getFournisseur());
    }

    /**
     * Déclenche un appel vocal automatisé vers la patiente ou l'accompagnant.
     * Lève ProviderCommunicationException en cas d'indisponibilité ou d'erreur API.
     */
    ProviderSendResult lancerAppelVocal(String numeroDestinataire, String scriptVocal, Long rappelId);
}
