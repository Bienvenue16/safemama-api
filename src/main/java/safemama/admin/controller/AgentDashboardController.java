package safemama.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import safemama.admin.dto.AgentDashboardResponse;
import safemama.admin.service.AgentDashboardService;
import safemama.security.config.AuthenticatedUser;

/**
 * Tableau de bord de l'agent de santé (KPI + consultations du jour + alertes récentes).
 * Réservé aux rôle AGENT_SANTE et ADMIN.
 */
@RestController
@RequestMapping("/api/v1/agent/dashboard")
@PreAuthorize("hasAnyRole('AGENT_SANTE', 'ADMIN')")
@Tag(name = "Tableau de bord agent de santé", description = "Indicateurs (kpi, consultations du jour, alertes) calculés en base")
@SecurityRequirement(name = "bearerAuth")
public class AgentDashboardController {

    private final AgentDashboardService agentDashboardService;

    public AgentDashboardController(AgentDashboardService agentDashboardService) {
        this.agentDashboardService = agentDashboardService;
    }

    @GetMapping
    @Operation(summary = "Récupérer le tableau de bord agent de santé")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Tableau de bord calculé"),
            @ApiResponse(responseCode = "403", description = "Accès refusé"),
    })
    public ResponseEntity<AgentDashboardResponse> tableauDeBord(
            @RequestParam(required = false) Long cspsId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        Long effectiveCspsId = currentUser != null && currentUser.isAdmin()
                ? cspsId        // null → tout le périmètre global
                : currentUser != null ? currentUser.cspsId() : null;
        return ResponseEntity.ok(agentDashboardService.construireDashboard(effectiveCspsId, java.util.Locale.getDefault()));
    }
}
