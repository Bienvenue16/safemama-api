package safemama.admin.dto;

import java.time.Instant;

/**
 * Indicateurs agrégés de la plateforme (ADM-05).
 * Ne contient aucune donnée nominative afin de préserver la confidentialité.
 */
public record StatistiquesGeneralesResponse(
        Long cspsId,
        Instant periodeDebut,
        Instant periodeFin,
        long nombreCspsActifs,
        long nombrePatientesInscrites,
        long nombreAgentsSanteActifs,
        long nombreAscActifs,
        long nombreRendezVous,
        double tauxPresencePourcent
) {
}