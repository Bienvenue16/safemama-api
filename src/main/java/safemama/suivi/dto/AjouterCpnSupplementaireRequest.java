
package safemama.suivi.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record AjouterCpnSupplementaireRequest(

        @NotNull(message = "Le code CPN est obligatoire")
        @Pattern(
                regexp = "CPN[5-8]",
                message = "Le code doit être CPN5, CPN6, CPN7 ou CPN8"
        )
        String code,

        @NotNull(message = "La date prévue est obligatoire")
        LocalDate datePrevue

) {
}
