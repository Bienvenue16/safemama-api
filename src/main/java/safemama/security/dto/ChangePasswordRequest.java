package safemama.security.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Requête de changement de mot de passe par un utilisateur connecté.
 * Applique une politique minimale de robustesse (OWASP ASVS).
 */
public record ChangePasswordRequest(
        @NotBlank(message = "Le mot de passe actuel est obligatoire")
        String ancienMotDePasse,

        @NotBlank(message = "Le nouveau mot de passe est obligatoire")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,128}$",
                message = "Le mot de passe doit contenir entre 8 et 128 caractères, dont une majuscule, une minuscule et un chiffre"
        )
        String nouveauMotDePasse
) {
}