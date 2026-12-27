package safemama.patiente.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import safemama.Entity.CanalCommunication;
import safemama.Entity.CanalConsultation;
import safemama.Entity.ProfilAlphabetisation;
import safemama.Entity.StatutMaternite;
import safemama.Entity.LienDeParente;

public record CreatePatienteRequest(

        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 100)
        String nom,

        @NotBlank(message = "Le prénom est obligatoire")
        @Size(max = 100)
        String prenom,

        @NotNull(message = "L'âge est obligatoire")
        @Min(value = 0, message = "L'âge ne peut pas être négatif")
        @Max(value = 120, message = "L'âge ne peut pas dépasser 120 ans")
        Integer age,

        @NotBlank(message = "Le village est obligatoire")
        @Size(max = 150)
        String village,

        @Size(max = 255)
        String adresse,

        @NotNull(message = "Le profil d'alphabétisation est obligatoire")
        ProfilAlphabetisation profilAlphabetisation,

        @NotNull(message = "Le statut de maternité est obligatoire")
        StatutMaternite statutMaternite,

        @NotNull(message = "Le canal de communication est obligatoire")
        CanalCommunication canalCommunicationPrefere,

        @NotNull(message = "Le canal de consultation est obligatoire")
        CanalConsultation canalConsultation,

        @NotBlank(message = "Le numéro de téléphone est obligatoire")
        @Size(max = 20)
        String numeroTelephone,

        @NotNull(message = "Le consentement de la patiente est obligatoire")
        @AssertTrue(message = "Le consentement de la patiente doit être accepté")
        Boolean consentement,

        Long cspsId,

        @Valid
        AccompagnantRequest accompagnant
) {

    public record AccompagnantRequest(

            @NotBlank(message = "Le nom de l'accompagnant est obligatoire")
            @Size(max = 100)
            String nom,

            @NotBlank(message = "Le prénom de l'accompagnant est obligatoire")
            @Size(max = 100)
            String prenom,

            @NotBlank(message = "Le téléphone de l'accompagnant est obligatoire")
            @Size(max = 20)
            String numeroTelephone,

            @NotNull(message = "Le lien de parenté est obligatoire")
            LienDeParente lienDeParente
    ) {
    }
}