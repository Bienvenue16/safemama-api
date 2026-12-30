package safemama.chatbot.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Données de création/modification d'un conseil éducatif (/api/v1/conseils-educatifs).
 * Les champs inconnus (ex. id omis) sont ignorés pour rester compatible avec les
 * anciens payloads front qui envoient un champ id optionnel.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MessageEducatifRequest(
        @NotBlank(message = "Le titre est obligatoire")
        @Size(max = 300, message = "Le titre ne doit pas dépasser 300 caractères")
        String titre,

        @NotBlank(message = "Le contenu est obligatoire")
        @Size(max = 20000, message = "Le contenu ne doit pas dépasser 20000 caractères")
        String contenu,

        @NotBlank(message = "La catégorie est obligatoire")
        @Size(max = 100, message = "La catégorie ne doit pas dépasser 100 caractères")
        String categorie,

        @Size(max = 500, message = "La référence source ne doit pas dépasser 500 caractères")
        String referenceSource,

        boolean publie
) {
}
