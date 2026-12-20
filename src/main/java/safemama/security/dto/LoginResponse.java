package safemama.security.dto;

/**
 * Réponse retournée après une authentification réussie (standard Bearer JWT).
 */
public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        UserProfileResponse utilisateur
) {
}