package com.safemama.chatbot.dto;

import com.safemama.chatbot.model.NiveauGravite;
import java.util.Map;

public record ChatbotStatsDTO(
        long totalSessions,
        long totalMessages,
        long totalOrientationsCsps,
        double tauxOrientationCsps,
        Map<NiveauGravite, Long> repartitionGravite,
        Map<String, Long> themesFrequents
) {}
