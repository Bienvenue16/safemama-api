package safemama.suivi.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record EnregistrerVaccinationRequest(

        @NotNull(message = "La date d'administration est obligatoire")
        LocalDate dateAdministration,

        @Size(max = 100, message = "Le numéro de lot ne doit pas dépasser 100 caractères")
        String numeroLot,

        @Size(max = 2000, message = "Les observations ne doivent pas dépasser 2000 caractères")
        String observations

) {
}