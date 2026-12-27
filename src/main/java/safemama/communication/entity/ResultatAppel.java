package safemama.communication.entity;

/**
 * Résultat d'un appel vocal de confirmation ou d'alerte (PAT-04 / Diagramme de classes).
 */
public enum ResultatAppel {
    /** Appel déclenché, en attente du retour DTMF (touche 1 ou 2) ou du statut final. */
    EN_ATTENTE,
    /** La patiente a appuyé sur la touche 1 ("Je viens"). */
    CONFIRME,
    /** La patiente a appuyé sur la touche 2 ("Je ne peux pas"). */
    REFUSE,
    /** Aucune réponse après sonnerie (déclenche une nouvelle tentative puis escalade accompagnant). */
    NON_REPONDU,
    /** Appel d'information à l'accompagnant ou d'alerte critique abouti. */
    ACCOMPAGNANT_INFORME,
    /** Erreur technique lors de l'appel côté fournisseur (Plivo). */
    ECHEC_TECHNIQUE
}
