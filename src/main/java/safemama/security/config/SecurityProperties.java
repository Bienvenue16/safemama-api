package safemama.security.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Propriétés de sécurité chargées depuis application.yml (préfixe "safemama.security").
 * Utilise des records Java 21 pour garantir l'immuabilité de la configuration.
 */
@ConfigurationProperties(prefix = "safemama.security")
public record SecurityProperties(
        Jwt jwt,
        Login login,
        Cors cors
) {
    public record Jwt(
            String secret,
            String issuer,
            long accessTokenExpirationMinutes
    ) {
    }

    public record Login(
            int maxFailedAttempts,
            long lockoutDurationMinutes
    ) {
    }

    public record Cors(
            List<String> allowedOrigins
    ) {
    }
}