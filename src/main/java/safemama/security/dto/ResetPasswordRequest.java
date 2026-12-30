package safemama.security.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Demande de réinitialisation de mot de passe (lien/token à usage unique).
 * Identifiant = téléphone (+226XXXXXXXX) ou e-mail, au même format que la connexion.
 */
public record ResetPasswordRequest(
        @NotBlank(message = "L'identifiant (numéro de téléphone ou e-mail) est obligatoire")
        @Size(max = 150, message = "L'identifiant ne doit pas dépasser 150 caractères")
        String identifiant
) {
}
