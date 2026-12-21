package safemama.admin.dto;

import java.time.Instant;

/**
 * Représentation JSON d'une version des règles du calendrier de suivi.
 */
public record RegleCalendrierResponse(
        Long id,
        int version,
        int nombreCpn,
        int nombreCpnCles,
        int intervalleCpnJours,
        int intervalleCpnCleJours,
        int delaiRattrapageMemeMoisJours,
        int delaiRattrapageHorsMoisJours,
        int seuilAlerteRetardJours,
        String description,
        boolean actif,
        Long modifieParId,
        String modifieParNomComplet,
        Instant createdAt
) {
}