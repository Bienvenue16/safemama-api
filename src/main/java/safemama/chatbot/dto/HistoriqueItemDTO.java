package safemama.chatbot.dto;

import safemama.chatbot.model.NiveauGravite;
import java.time.LocalDateTime;
import java.util.UUID;

public record HistoriqueItemDTO(
        UUID messageId,
        String prompt,
        String reponse,
        NiveauGravite graviteDetectee,
        boolean orientationProfessionnel,
        LocalDateTime dateCreation
) {}
