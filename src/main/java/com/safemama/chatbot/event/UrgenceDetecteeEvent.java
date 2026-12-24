package com.safemama.chatbot.event;

import com.safemama.chatbot.model.NiveauGravite;
import java.time.LocalDateTime;

public record UrgenceDetecteeEvent(
        Long patienteId,
        String sessionId,
        NiveauGravite gravite,
        LocalDateTime dateDetection
) {}
