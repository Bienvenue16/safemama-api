package com.safemama.chatbot.controller;

import com.safemama.chatbot.dto.MessageEducatifDTO;
import com.safemama.chatbot.service.MessageEducatifService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/conseils-educatifs")
public class MessageEducatifController {

    private final MessageEducatifService service;

    public MessageEducatifController(MessageEducatifService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('PATIENTE', 'MEDECIN', 'AGENT_SANTE', 'AGENT', 'ASC', 'ADMIN')")
    public ResponseEntity<List<MessageEducatifDTO>> lister() {
        return ResponseEntity.ok(service.lister());
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('MEDECIN', 'AGENT_SANTE', 'ADMIN')")
    public ResponseEntity<MessageEducatifDTO> creer(@RequestBody MessageEducatifDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.creer(dto));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('MEDECIN', 'AGENT_SANTE', 'ADMIN')")
    public ResponseEntity<MessageEducatifDTO> mettreAJour(@PathVariable UUID id, @RequestBody MessageEducatifDTO dto) {
        return ResponseEntity.ok(service.mettreAJour(id, dto));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> supprimer(@PathVariable UUID id) {
        service.supprimer(id);
        return ResponseEntity.noContent().build();
    }
}
