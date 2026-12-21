package safemama.security.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Données reçues lors d'une demande de connexion (téléphone ou e-mail + mot de passe).
 */
public record LoginRequest(
        @NotBlank(message = "L'identifiant (numéro de téléphone ou e-mail) est obligatoire")
        String identifiant,

        @NotBlank(message = "Le mot de passe est obligatoire")
        String motDePasse
) {
}