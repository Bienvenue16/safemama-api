package safemama.chatbot.controller;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import safemama.chatbot.dto.ChatbotRequestDTO;
import safemama.chatbot.dto.ChatbotResponseDTO;
import safemama.chatbot.dto.ChatbotStatsDTO;
import safemama.chatbot.dto.HistoriqueItemDTO;
import safemama.chatbot.dto.MessageEducatifDTO;
import safemama.chatbot.service.IChatbotOperations;

@RestController
@RequestMapping("/api/v1/chatbot")
@Tag(name = "Chatbot & Éducation sanitaire", description = "Assistant éducatif PATIENTE/MEDECIN, RAG local, coupe-circuit critique")
@SecurityRequirement(name = "bearerAuth")
public class ChatbotController {

    private final IChatbotOperations chatbotOperations;

    public ChatbotController(IChatbotOperations chatbotOperations) {
        this.chatbotOperations = chatbotOperations;
    }

    @PostMapping("/messages")
    @PreAuthorize("hasAnyRole('PATIENTE', 'AGENT_SANTE')")
    @Operation(summary = "Envoyer un message au chatbot", description = "Traitement anonymisé et orientation (coupe-circuit CRITIQUE)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Réponse générée ou orientation CSPS"),
            @ApiResponse(responseCode = "400", description = "Message invalide"),
            @ApiResponse(responseCode = "403", description = "Accès refusé (session étrangère)"),
    })
    public ResponseEntity<ChatbotResponseDTO> envoyerMessage(@RequestBody ChatbotRequestDTO request) {
        return ResponseEntity.ok(chatbotOperations.recevoirPrompt(request.prompt(), request.sessionId()));
    }

    @GetMapping("/historique")
    @PreAuthorize("hasAnyRole('PATIENTE', 'ADMIN')")
    @Operation(summary = "Historique d'une session", description = "Retourne les messages anonymisés d'une session")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Historique des messages"),
            @ApiResponse(responseCode = "403", description = "Accès refusé"),
    })
    public ResponseEntity<List<HistoriqueItemDTO>> obtenirHistorique(@RequestParam String sessionId) {
        return ResponseEntity.ok(chatbotOperations.obtenirHistorique(sessionId));
    }

    @PostMapping("/medecin/rediger-conseil")
    @PreAuthorize("hasRole('AGENT_SANTE')")
    @Operation(summary = "Rédiger un conseil éditorial (médecin)", description = "Brouillon non publié, persistant en base")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Brouillon créé"),
            @ApiResponse(responseCode = "400", description = "Message invalide"),
            @ApiResponse(responseCode = "403", description = "Accès refusé"),
    })
    public ResponseEntity<MessageEducatifDTO> redigerConseil(@RequestBody ChatbotRequestDTO request) {
        return ResponseEntity.ok(chatbotOperations.redigerConseilMedecin(request.prompt()));
    }

    @GetMapping("/stats")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Statistiques du chatbot")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Statistiques agrégées"),
            @ApiResponse(responseCode = "403", description = "Accès réservé à l'administrateur"),
    })
    public ResponseEntity<ChatbotStatsDTO> obtenirStats() {
        return ResponseEntity.ok(chatbotOperations.obtenirStatistiques());
    }
}
