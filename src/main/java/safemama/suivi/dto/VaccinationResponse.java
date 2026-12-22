
package safemama.suivi.dto;

import java.time.Instant;
import java.time.LocalDate;

import safemama.suivi.entity.CategorieEcheance;

public record VaccinationResponse(
        Long id,
        Long echeanceId,
        String codeEcheance,
        CategorieEcheance categorie,
        LocalDate dateAdministration,
        String numeroLot,
        Long professionnelId,
        String professionnelNom,
        String professionnelPrenom,
        String observations,
        Instant createdAt
) {
}
