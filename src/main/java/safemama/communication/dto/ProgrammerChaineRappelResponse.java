package safemama.communication.dto;

/**
 * Réponse lors de la programmation d'une chaîne complète de rappels pour un rendez-vous.
 */
public record ProgrammerChaineRappelResponse(
        RappelResponse sms,
        RappelResponse appelPatiente,
        RappelResponse appelAccompagnant
) {
}
