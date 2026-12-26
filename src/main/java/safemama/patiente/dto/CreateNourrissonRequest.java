
package safemama.patiente.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import safemama.Entity.SexeNourrisson;

public record CreateNourrissonRequest(

        @NotBlank(message = "Le nom du nourrisson est obligatoire")
        @Size(max = 100)
        String nom,

        @NotNull(message = "Le sexe du nourrisson est obligatoire")
        SexeNourrisson sexe,

        @DecimalMin(value = "0.01", message = "Le poids doit être positif")
        @Digits(integer = 3, fraction = 2)
        BigDecimal poids,

        @NotNull(message = "La date de naissance est obligatoire")
        LocalDate dateNaissance

) {}
