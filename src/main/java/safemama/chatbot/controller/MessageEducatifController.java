package safemama.chatbot.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import safemama.chatbot.dto.MessageEducatifDTO;
import safemama.chatbot.service.MessageEducatifService;

@RestController
@RequestMapping("/api/v1/conseils-educatifs")
@Tag(name = "Conseils éducatifs", description = "Bibliothèque de contenus validés et modération RAG")
@SecurityRequirement(name = "bearerAuth")
public class MessageEducatifController {

    private final MessageEducatifService service;

    public MessageEducatifController(MessageEducatifService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('PATIENTE', 'AGENT_SANTE', 'ASC', 'ADMIN')")
    @Operation(summary = "Lister les conseils éducatifs (publiés uniquement pour Patiente et ASC)")
    public ResponseEntity<List<MessageEducatifDTO>> lister() {
        return ResponseEntity.ok(service.lister());
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('AGENT_SANTE', 'ADMIN')")
    @Operation(summary = "Créer un conseil éducatif")
    public ResponseEntity<MessageEducatifDTO> creer(@RequestBody MessageEducatifDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.creer(dto));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('AGENT_SANTE', 'ADMIN')")
    @Operation(summary = "Mettre à jour, publier ou dépublier un conseil éducatif")
    public ResponseEntity<MessageEducatifDTO> mettreAJour(
            @PathVariable UUID id,
            @RequestBody MessageEducatifDTO dto
    ) {
        return ResponseEntity.ok(service.mettreAJour(id, dto));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Supprimer définitivement un conseil éducatif (ADMIN)")
    public ResponseEntity<Void> supprimer(@PathVariable UUID id) {
        service.supprimer(id);
        return ResponseEntity.noContent().build();
    }
}
