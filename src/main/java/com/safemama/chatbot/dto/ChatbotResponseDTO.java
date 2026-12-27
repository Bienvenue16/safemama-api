package com.safemama.chatbot.dto;

import com.safemama.chatbot.model.NiveauGravite;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record ChatbotResponseDTO(
        UUID messageId,
        String sessionId,
        String reponse,
        NiveauGravite graviteDetectee,
        boolean orientationProfessionnel,
        boolean informationDisponible,
        List<String> references,
        LocalDateTime dateCreation
) {}
