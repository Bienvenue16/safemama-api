package safemama.suivi.dto;

import java.time.LocalDate;

import safemama.suivi.entity.CategorieEcheance;
import safemama.suivi.entity.StatutEcheance;

public record EcheanceSuiviResponse(
        Long id,
        Long dossierId,
        Long nourrissonId,
        CategorieEcheance categorie,
        String code,
        LocalDate dateDebut,
        LocalDate dateFin,
        StatutEcheance statut,
        LocalDate dateRealisation
) {
}