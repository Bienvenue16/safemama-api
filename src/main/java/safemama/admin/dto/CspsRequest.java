package safemama.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Données d'entrée pour créer ou modifier un centre de santé (CSPS).
 */
public record CspsRequest(
        @NotBlank(message = "Le nom du CSPS est obligatoire")
        @Size(max = 150, message = "Le nom du CSPS ne doit pas dépasser 150 caractères")
        String nom,

        @NotBlank(message = "La localité est obligatoire")
        @Size(max = 150, message = "La localité ne doit pas dépasser 150 caractères")
        String localite
) {
}