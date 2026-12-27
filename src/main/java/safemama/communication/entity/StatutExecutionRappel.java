package safemama.communication.entity;

/**
 * Cycle de vie d'exécution d'un rappel (AGT-08 / ADM-06 / ENF-21).
 * Un envoi en échec ne passe jamais en ENVOYE.
 */
public enum StatutExecutionRappel {
    /** Programmé et en attente de sa plage horaire ou du rappel parent (SMS avant appel). */
    PROGRAMME,
    /** Pris en charge par le planificateur pour envoi au fournisseur. */
    EN_COURS,
    /** Transmis et accepté par le fournisseur télécom. */
    ENVOYE,
    /** Échec de transmission (conservé pour reprise automatique ou visible par l'agent/admin). */
    ECHEC,
    /** Annulé (ex. patiente déjà confirmée en ligne ou rendez-vous annulé). */
    ANNULE
}
