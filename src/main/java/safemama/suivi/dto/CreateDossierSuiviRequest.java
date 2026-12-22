package safemama.suivi.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

import safemama.Entity.TypeDateReference;

public record CreateDossierSuiviRequest(

        @NotNull(message = "Le type de date de référence est obligatoire")
        TypeDateReference typeDateReference,

        @NotNull(message = "La date de référence est obligatoire")
        LocalDate dateReference

) {
}