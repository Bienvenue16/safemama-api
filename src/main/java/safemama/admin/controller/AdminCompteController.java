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
import safemama.admin.dto.CreateCompteRequest;
import safemama.admin.dto.UpdateCompteRequest;
import safemama.admin.service.AdminCompteService;
import safemama.security.config.AuthenticatedUser;
import safemama.security.dto.UserProfileResponse;
import safemama.security.entity.Role;

/**
 * Endpoints d'administration des comptes utilisateurs (ADM-01 et ADM-02).
 */
@RestController
@RequestMapping("/api/v1/admin/comptes")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Administration - Comptes", description = "Création, modification et désactivation de comptes (ADM-01 / ADM-02)")
public class AdminCompteController {

    private final AdminCompteService adminCompteService;

    @GetMapping
    @Operation(summary = "Lister les comptes", description = "Filtres optionnels par rôle et/ou CSPS")
    public ResponseEntity<List<UserProfileResponse>> lister(
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) Long cspsId
    ) {
        return ResponseEntity.ok(adminCompteService.lister(role, cspsId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un compte par son identifiant")
    public ResponseEntity<UserProfileResponse> consulter(@PathVariable Long id) {
        return ResponseEntity.ok(adminCompteService.consulter(id));
    }

    @PostMapping
    @Operation(summary = "Créer un compte utilisateur (ADM-01)")
    public ResponseEntity<UserProfileResponse> creer(
            @Valid @RequestBody CreateCompteRequest request,
            @AuthenticationPrincipal AuthenticatedUser admin,
            HttpServletRequest httpRequest
    ) {
        UserProfileResponse created = adminCompteService.creer(request, admin.id(), httpRequest.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un compte utilisateur")
    public ResponseEntity<UserProfileResponse> modifier(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCompteRequest request,
            @AuthenticationPrincipal AuthenticatedUser admin,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(adminCompteService.modifier(id, request, admin.id(), httpRequest.getRemoteAddr()));
    }

    @PatchMapping("/{id}/desactiver")
    @Operation(summary = "Désactiver un compte et révoquer ses sessions (ADM-02)")
    public ResponseEntity<UserProfileResponse> desactiver(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser admin,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(adminCompteService.desactiver(id, admin.id(), httpRequest.getRemoteAddr()));
    }

    @PatchMapping("/{id}/reactiver")
    @Operation(summary = "Réactiver un compte désactivé")
    public ResponseEntity<UserProfileResponse> reactiver(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser admin,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(adminCompteService.reactiver(id, admin.id(), httpRequest.getRemoteAddr()));
    }
}