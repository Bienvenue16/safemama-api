package safemama.admin.dto;

import java.time.Instant;

import safemama.security.entity.TypeEvenementAcces;

/**
 * Vue JSON d'une entrée du journal d'audit des accès.
 */
public record JournalAccesResponse(
        Long id,
        Long utilisateurId,
        String identifiantTente,
        TypeEvenementAcces typeEvenement,
        boolean succes,
        String adresseIp,
        String details,
        Instant dateEvenement
) {
}