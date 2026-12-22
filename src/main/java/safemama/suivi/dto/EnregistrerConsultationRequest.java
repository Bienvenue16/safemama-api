
package safemama.suivi.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import safemama.Entity.TypeConsultation;

public record EnregistrerConsultationRequest(

        @NotNull(message = "La date de consultation est obligatoire")
        LocalDate dateConsultation,

        @NotNull(message = "Le type de consultation est obligatoire")
        TypeConsultation typeConsultation,

        Long echeanceId,

        @Size(max = 2000, message = "Les observations ne doivent pas dépasser 2000 caractères")
        String observations

) {
}
