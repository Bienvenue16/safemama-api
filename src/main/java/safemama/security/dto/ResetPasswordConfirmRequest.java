package safemama.security.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Confirmation de réinitialisation de mot de passe à l'aide d'un jeton.
 * Applique la même politique de robustesse que le changement de mot de passe (OWASP ASVS).
 */
public record ResetPasswordConfirmRequest(
        @NotBlank(message = "Le jeton de réinitialisation est obligatoire")
        @Size(max = 100, message = "Le jeton ne doit pas dépasser 100 caractères")
        String token,

        @NotBlank(message = "Le nouveau mot de passe est obligatoire")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,128}$",
                message = "Le mot de passe doit contenir entre 8 et 128 caractères, dont une majuscule, une minuscule et un chiffre"
        )
        String nouveauMotDePasse
) {
}
