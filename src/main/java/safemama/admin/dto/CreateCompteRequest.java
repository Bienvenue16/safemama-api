package safemama.admin.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import safemama.security.entity.Role;

/**
 * Données requises par l'administrateur pour créer un nouveau compte (ADM-01).
 */
public record CreateCompteRequest(
        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 100)
        String nom,

        @NotBlank(message = "Le prénom est obligatoire")
        @Size(max = 100)
        String prenom,

        @NotBlank(message = "Le numéro de téléphone est obligatoire")
        String numeroTelephone,

        @Email(message = "L'adresse e-mail n'est pas valide")
        @Size(max = 150)
        String email,

        @NotBlank(message = "Le mot de passe initial est obligatoire")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,128}$",
                message = "Le mot de passe doit contenir entre 8 et 128 caractères, dont une majuscule, une minuscule et un chiffre"
        )
        String motDePasseInitial,

        @NotNull(message = "Le rôle est obligatoire")
        Role role,

        @Size(max = 100)
        String fonction,

        @Size(max = 150)
        String village,

        Long cspsId
) {
}