package safemama.security.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Données reçues lors d'une demande de connexion (téléphone ou e-mail + mot de passe).
 */
public record LoginRequest(
        @NotBlank(message = "L'identifiant (numéro de téléphone ou e-mail) est obligatoire")
        @Size(max = 150, message = "L'identifiant ne doit pas dépasser 150 caractères")
        String identifiant,

        @NotBlank(message = "Le mot de passe est obligatoire")
        @Size(max = 128, message = "Le mot de passe ne doit pas dépasser 128 caractères")
        String motDePasse
) {
}