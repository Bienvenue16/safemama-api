package safemama.communication.provider;

import safemama.communication.entity.FournisseurCommunication;

/**
 * Interface commune des passerelles SMS (pattern Stratégie — ENF-35).
 * Permet d'ajouter ou remplacer un opérateur (Orange SMS, BBG SMS, Twilio, etc.)
 * sans modifier l'orchestrateur ni le planificateur.
 */
public interface SmsProvider {

    /** Identifiant du fournisseur implémenté. */
    FournisseurCommunication getFournisseur();

    /** Indique s'il s'agit d'un fournisseur de secours (true pour BBG SMS, false pour Orange SMS). */
    boolean isSecours();

    /** Priorité d'essai (plus petite valeur = essayé en premier). */
    int getPriorite();

    /** Indique si le fournisseur est activé dans la configuration courante. */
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
     * Transmet un SMS déjà validé (<= 160 caractères GSM-7) au fournisseur.
     * Lève ProviderCommunicationException en cas de panne ou de refus.
     */
    ProviderSendResult envoyerSms(String numeroDestinataire, String expediteur, String contenu);
}
