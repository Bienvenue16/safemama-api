package safemama.security.dto;

/**
 * Réponse générique à une demande de réinitialisation de mot de passe.
 * Ne divulgue PAS l'existence du compte ni l'état réel de la demande.
 */
public record ResetPasswordResponse(
        String message
) {
}
