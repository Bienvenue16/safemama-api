package safemama.chatbot.controller;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpStatus;

import safemama.chatbot.dto.MessageEducatifDTO;
import safemama.chatbot.dto.MessageEducatifRequest;
import safemama.chatbot.service.MessageEducatifService;
import safemama.security.config.AuthenticatedUser;

/**
 * Endpoints REST des conseils éducatifs (/api/v1/conseils-educatifs).
 *
 * <p>Publication : visible par tous les rôles authentifiés.
 * Écriture et suppression : réservés à l'administrateur.</p>
 */
@RestController
@RequestMapping("/api/v1/conseils-educatifs")
@RequiredArgsConstructor
@Tag(name = "Conseils éducatifs", description = "Bibliothèque des conseils validés (lecture publique authentifiée ; écriture admin)")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAnyRole('PATIENTE', 'AGENT_SANTE', 'ASC', 'ADMIN')")
public class MessageEducatifController {

    private final MessageEducatifService messageEducatifService;

    @GetMapping
    @Operation(
            summary = "Lister les conseils éducatifs",
            description = "Administrateur : tous les conseils. Autres rôles : uniquement les conseils publiés."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des conseils"),
            @ApiResponse(responseCode = "401", description = "Authentification requise"),
    })
    public ResponseEntity<List<MessageEducatifDTO>> lister(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(messageEducatifService.lister(currentUser != null && currentUser.isAdmin()));
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Consulter un conseil éducatif",
            description = "Administrateur : tout conseil. Autres rôles : uniquement les conseils publiés (404 sinon)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Conseil"),
            @ApiResponse(responseCode = "401", description = "Authentification requise"),
            @ApiResponse(responseCode = "404", description = "Conseil introuvable ou non publié"),
    })
    public ResponseEntity<MessageEducatifDTO> consulter(
            @PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(messageEducatifService.consulter(id, currentUser != null && currentUser.isAdmin()));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Créer un conseil éducatif (admin)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Conseil créé"),
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "403", description = "Accès réservé à l'administrateur"),
    })
    public ResponseEntity<MessageEducatifDTO> creer(
            @Valid @RequestBody MessageEducatifRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        MessageEducatifDTO created = messageEducatifService.creer(request, currentUser != null ? currentUser.id() : null);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Mettre à jour un conseil éducatif (admin)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Conseil mis à jour"),
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "403", description = "Accès réservé à l'administrateur"),
            @ApiResponse(responseCode = "404", description = "Conseil introuvable"),
    })
    public ResponseEntity<MessageEducatifDTO> mettreAJour(
            @PathVariable UUID id,
            @Valid @RequestBody MessageEducatifRequest request
    ) {
        return ResponseEntity.ok(messageEducatifService.mettreAJour(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Supprimer un conseil éducatif (admin)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Conseil supprimé"),
            @ApiResponse(responseCode = "403", description = "Accès réservé à l'administrateur"),
            @ApiResponse(responseCode = "404", description = "Conseil introuvable"),
    })
    public ResponseEntity<Void> supprimer(@PathVariable UUID id) {
        messageEducatifService.supprimer(id);
        return ResponseEntity.noContent().build();
    }
}
