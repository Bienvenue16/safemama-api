package safemama.admin.dto;

import java.time.Instant;

/**
 * Représentation JSON d'un centre de santé (CSPS).
 */
public record CspsResponse(
        Long id,
        String nom,
        String localite,
        boolean actif,
        Instant createdAt,
        Instant updatedAt
) {
}