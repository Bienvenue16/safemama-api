package safemama.communication.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Requête d'appel vocal d'urgence suite à une alerte critique du chatbot (Module 5 -> Module 4).
 * Le script vocal généré ne mentionne jamais de symptôme ni de diagnostic (PAT-09).
 */
public record AlerteCritiqueAppelRequest(
        Long patienteId,
        Long cspsId,
        @Size(max = 100)
        String nomCsps,
        @Size(max = 150)
        String patienteNom,
        @NotBlank(message = "Le numéro de téléphone de la patiente est obligatoire")
        String patienteTelephone,
        @Size(max = 150)
        String accompagnantNom,
        String accompagnantTelephone,
        Boolean executerImmediatement
) {
}
