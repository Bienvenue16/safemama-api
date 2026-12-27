package com.safemama.chatbot.port.dto;

import java.util.UUID;

public record ExtraitDocumentaire(
        UUID id,
        String titre,
        String contenu,
        String categorie,
        String referenceSource
) {}
