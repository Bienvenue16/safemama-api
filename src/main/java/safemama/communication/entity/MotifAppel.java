package safemama.communication.entity;

/**
 * Motif strictement autorisé pour un appel vocal (AGT-08) :
 * les appels sont réservés aux confirmations de rendez-vous,
 * aux relances accompagnant et aux alertes médicales critiques (Module 5).
 */
public enum MotifAppel {
    CONFIRMATION_RDV,
    RELANCE_ACCOMPAGNANT,
    ALERTE_CRITIQUE
}
