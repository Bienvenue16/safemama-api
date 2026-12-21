package safemama.admin.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import safemama.admin.dto.RegleCalendrierRequest;
import safemama.admin.dto.RegleCalendrierResponse;
import safemama.admin.service.RegleCalendrierService;
import safemama.security.config.AuthenticatedUser;

/**
 * Endpoints d'administration du paramétrage versionné des règles du calendrier (ADM-04).
 */
@RestController
@RequestMapping("/api/v1/admin/regles-calendrier")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Administration - Règles calendrier", description = "Paramétrage versionné des protocoles CPN/suivi (ADM-04)")
public class AdminRegleCalendrierController {

    private final RegleCalendrierService regleCalendrierService;

    @GetMapping("/active")
    @Operation(summary = "Consulter la version active des règles du calendrier")
    public ResponseEntity<RegleCalendrierResponse> consulterActive() {
        return ResponseEntity.ok(regleCalendrierService.consulterRegleActive());
    }

    @GetMapping("/historique")
    @Operation(summary = "Consulter l'historique de toutes les versions des règles")
    public ResponseEntity<List<RegleCalendrierResponse>> listerHistorique() {
        return ResponseEntity.ok(regleCalendrierService.listerHistorique());
    }

    @PutMapping
    @Operation(summary = "Enregistrer une nouvelle version active des règles du calendrier")
    public ResponseEntity<RegleCalendrierResponse> mettreAJour(
            @Valid @RequestBody RegleCalendrierRequest request,
            @AuthenticationPrincipal AuthenticatedUser admin,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(
                regleCalendrierService.mettreAJour(request, admin.id(), httpRequest.getRemoteAddr())
        );
    }
}