package com.safemama.chatbot.controller;

import com.safemama.chatbot.dto.ChatbotRequestDTO;
import com.safemama.chatbot.dto.ChatbotResponseDTO;
import com.safemama.chatbot.dto.ChatbotStatsDTO;
import com.safemama.chatbot.dto.HistoriqueItemDTO;
import com.safemama.chatbot.dto.MessageEducatifDTO;
import com.safemama.chatbot.service.IChatbotOperations;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/chatbot")
public class ChatbotController {

    private final IChatbotOperations chatbotOperations;

    public ChatbotController(IChatbotOperations chatbotOperations) {
        this.chatbotOperations = chatbotOperations;
    }

    @PostMapping("/messages")
    @PreAuthorize("hasAnyRole('PATIENTE', 'MEDECIN', 'AGENT_SANTE')")
    public ResponseEntity<ChatbotResponseDTO> envoyerMessage(@RequestBody ChatbotRequestDTO request) {
        return ResponseEntity.ok(chatbotOperations.recevoirPrompt(request.prompt(), request.sessionId()));
    }

    @GetMapping("/historique")
    @PreAuthorize("hasAnyRole('PATIENTE', 'ADMIN')")
    public ResponseEntity<List<HistoriqueItemDTO>> obtenirHistorique(@RequestParam String sessionId) {
        return ResponseEntity.ok(chatbotOperations.obtenirHistorique(sessionId));
    }

    @PostMapping("/medecin/rediger-conseil")
    @PreAuthorize("hasAnyRole('MEDECIN', 'AGENT_SANTE')")
    public ResponseEntity<MessageEducatifDTO> redigerConseil(@RequestBody ChatbotRequestDTO request) {
        return ResponseEntity.ok(chatbotOperations.redigerConseilMedecin(request.prompt()));
    }

    @GetMapping("/stats")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ChatbotStatsDTO> obtenirStats() {
        return ResponseEntity.ok(chatbotOperations.obtenirStatistiques());
    }
}
