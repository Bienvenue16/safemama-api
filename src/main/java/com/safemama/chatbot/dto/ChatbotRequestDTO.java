package com.safemama.chatbot.dto;

public record ChatbotRequestDTO(
        String prompt,
        String sessionId
) {}
