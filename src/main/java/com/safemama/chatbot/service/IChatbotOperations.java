package com.safemama.chatbot.service;

import com.safemama.chatbot.dto.ChatbotResponseDTO;
import com.safemama.chatbot.dto.ChatbotStatsDTO;
import com.safemama.chatbot.dto.HistoriqueItemDTO;
import com.safemama.chatbot.dto.MessageEducatifDTO;
import com.safemama.chatbot.model.NiveauGravite;
import com.safemama.chatbot.model.RoleUtilisateur;
import com.safemama.chatbot.port.dto.ExtraitDocumentaire;

import java.util.List;

public interface IChatbotOperations {
    ChatbotResponseDTO recevoirPrompt(String prompt, String sessionId);
    MessageEducatifDTO redigerConseilMedecin(String prompt);
    NiveauGravite detecterMotsClesARisque(String prompt);
    String orienterVersCSPS(String prompt, Long patienteId, NiveauGravite gravite);
    String genererReponse(String prompt, RoleUtilisateur role, List<ExtraitDocumentaire> sources);
    List<HistoriqueItemDTO> obtenirHistorique(String sessionId);
    ChatbotStatsDTO obtenirStatistiques();
}
