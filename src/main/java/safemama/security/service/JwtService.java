package safemama.security.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import safemama.security.config.SecurityProperties;
import safemama.security.entity.Utilisateur;

/**
 * Service responsable de la génération et de la validation cryptographique des tokens JWT (HS256).
 */
@Service
@RequiredArgsConstructor
public class JwtService {

    private final JwtEncoder jwtEncoder;
    private final JwtDecoder jwtDecoder;
    private final SecurityProperties securityProperties;

    /**
     * Génère un Access Token JWT signé pour l'utilisateur authentifié.
     */
    public String generateAccessToken(Utilisateur utilisateur) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(
                securityProperties.jwt().accessTokenExpirationMinutes(),
                ChronoUnit.MINUTES
        );

        JwtClaimsSet.Builder claimsBuilder = JwtClaimsSet.builder()
                .issuer(securityProperties.jwt().issuer())
                .issuedAt(now)
                .expiresAt(expiresAt)
                // sub = identifiant technique immuable (meilleur que le téléphone qui peut changer)
                .subject(utilisateur.getId().toString())
                .claim("phone", utilisateur.getNumeroTelephone())
                .claim("role", utilisateur.getRole().name())
                // tv = tokenVersion, vérifié côté serveur pour permettre la révocation immédiate
                .claim("tv", utilisateur.getTokenVersion());

        if (utilisateur.getCsps() != null) {
            claimsBuilder.claim("cspsId", utilisateur.getCsps().getId());
        }

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claimsBuilder.build()))
                .getTokenValue();
    }

    /**
     * Décode le token JWT et vérifie sa signature HS256 ainsi que sa date d'expiration.
     * Lève une JwtException si le token est invalide, altéré ou expiré.
     */
    public Jwt decodeAndValidate(String token) {
        return jwtDecoder.decode(token);
    }

    /**
     * Retourne la durée de validité d'un token en secondes (renvoyée au client dans LoginResponse).
     */
    public long getAccessTokenExpirationSeconds() {
        return securityProperties.jwt().accessTokenExpirationMinutes() * 60L;
    }
}