package safemama.chatbot.service;

import safemama.chatbot.dto.ChatbotResponseDTO;
import safemama.chatbot.dto.ChatbotStatsDTO;
import safemama.chatbot.dto.HistoriqueItemDTO;
import safemama.chatbot.dto.MessageEducatifDTO;
import safemama.chatbot.model.NiveauGravite;
import safemama.chatbot.model.RoleUtilisateur;
import safemama.chatbot.port.dto.ExtraitDocumentaire;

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
