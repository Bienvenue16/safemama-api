package safemama.admin.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import safemama.admin.dto.CspsRequest;
import safemama.admin.dto.CspsResponse;
import safemama.admin.service.CspsService;
import safemama.security.config.AuthenticatedUser;

/**
 * Endpoints d'administration des centres de santé CSPS (ADM-03).
 */
@RestController
@RequestMapping("/api/v1/admin/csps")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Administration - CSPS", description = "Gestion des centres de santé (ADM-03)")
public class AdminCspsController {

    private final CspsService cspsService;

    @GetMapping
    @Operation(summary = "Lister les CSPS")
    public ResponseEntity<List<CspsResponse>> lister(
            @RequestParam(defaultValue = "false") boolean actifsUniquement
    ) {
        return ResponseEntity.ok(cspsService.lister(actifsUniquement));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un CSPS par son identifiant")
    public ResponseEntity<CspsResponse> consulter(@PathVariable Long id) {
        return ResponseEntity.ok(cspsService.consulter(id));
    }

    @PostMapping
    @Operation(summary = "Créer un nouveau CSPS")
    public ResponseEntity<CspsResponse> creer(
            @Valid @RequestBody CspsRequest request,
            @AuthenticationPrincipal AuthenticatedUser admin,
            HttpServletRequest httpRequest
    ) {
        CspsResponse created = cspsService.creer(request, admin.id(), httpRequest.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un CSPS existant")
    public ResponseEntity<CspsResponse> modifier(
            @PathVariable Long id,
            @Valid @RequestBody CspsRequest request,
            @AuthenticationPrincipal AuthenticatedUser admin,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(cspsService.modifier(id, request, admin.id(), httpRequest.getRemoteAddr()));
    }

    @PatchMapping("/{id}/desactiver")
    @Operation(summary = "Désactiver un CSPS sans supprimer son historique")
    public ResponseEntity<CspsResponse> desactiver(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser admin,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(cspsService.desactiver(id, admin.id(), httpRequest.getRemoteAddr()));
    }

    @PatchMapping("/{id}/reactiver")
    @Operation(summary = "Réactiver un CSPS précédemment désactivé")
    public ResponseEntity<CspsResponse> reactiver(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser admin,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(cspsService.reactiver(id, admin.id(), httpRequest.getRemoteAddr()));
    }
}