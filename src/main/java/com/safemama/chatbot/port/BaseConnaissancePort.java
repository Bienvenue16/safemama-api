package com.safemama.chatbot.port;

import com.safemama.chatbot.port.dto.ExtraitDocumentaire;
import java.util.List;

public interface BaseConnaissancePort {
    List<ExtraitDocumentaire> rechercherContenusPertinents(String question);
}
