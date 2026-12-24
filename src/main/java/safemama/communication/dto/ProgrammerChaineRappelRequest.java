package safemama.communication.dto;

import java.time.Instant;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Requête de programmation d'une chaîne de rappel pour un rendez-vous (AGT-08 / PAT-03 / PAT-04 / ACC-01).
 * Programme d'abord un SMS d'information, puis (par défaut) un appel vocal de confirmation lié au SMS.
 */
public record ProgrammerChaineRappelRequest(
        @NotNull(message = "L'identifiant du rendez-vous est obligatoire")
        Long rendezVousId,

        Long patienteId,

        @NotNull(message = "L'identifiant du CSPS est obligatoire")
        Long cspsId,

        @NotBlank(message = "Le nom du CSPS est obligatoire")
        @Size(max = 100, message = "Le nom du CSPS ne doit pas dépasser 100 caractères")
        String nomCsps,

        @NotBlank(message = "La date du rendez-vous est obligatoire")
        @Size(max = 30)
        String dateRendezVous,

        @NotBlank(message = "L'heure du rendez-vous est obligatoire")
        @Size(max = 20)
        String heureRendezVous,

        @Size(max = 120)
        String documentsAApporter,

        @Size(max = 150)
        String patienteNom,

        @NotBlank(message = "Le numéro de téléphone de la patiente est obligatoire")
        String patienteTelephone,

        @Size(max = 150)
        String accompagnantNom,

        String accompagnantTelephone,

        /** Optionnel : si null, programmé au prochain créneau autorisé (08h-19h). */
        Instant dateEnvoiSms,

        /** Optionnel : si null, programmé après le SMS (délai configurable) dans la plage 09h-18h. */
        Instant dateAppelConfirmation,

        /** Par défaut true : enchaîne un appel vocal de confirmation après le SMS (AGT-08). */
        Boolean inclureAppelVocal,

        /** Si true, programme aussi un appel d'information direct à l'accompagnant (ACC-01). */
        Boolean notifierAccompagnantDesLeDepart,

        /** Optionnel : remplace le modèle SMS standard (vérifié GSM-7, confidentialité et <= 160 car.). */
        String contenuSmsPersonnalise,

        @Min(value = 1, message = "Le nombre maximal de tentatives doit être au moins 1")
        @Max(value = 5, message = "Le nombre maximal de tentatives ne peut pas dépasser 5")
        Integer maxTentatives
) {
}
