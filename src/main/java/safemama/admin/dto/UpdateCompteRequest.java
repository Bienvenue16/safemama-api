package safemama.admin.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Données modifiables d'un compte utilisateur par l'administrateur.
 */
public record UpdateCompteRequest(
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

        @Size(max = 100)
        String fonction,

        @Size(max = 150)
        String village,

        Long cspsId
) {
}