package safemama.communication.controller;

import java.time.Instant;
import java.util.Map;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import safemama.communication.dto.SimulerPanneFournisseurRequest;
import safemama.communication.dto.SuiviCommunicationsAdminResponse;
import safemama.communication.service.CommunicationAdminService;
import safemama.security.config.AuthenticatedUser;

/**
 * Endpoints d'administration du suivi des envois SMS/Appels et de la santé des passerelles (ADM-06 / ENF-19).
 */
@RestController
@RequestMapping("/api/v1/admin/communications")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Administration - Suivi Communications", description = "Tableau de suivi des envois, pannes et basculements Orange -> BBG (ADM-06)")
public class AdminCommunicationController {

    private final CommunicationAdminService communicationAdminService;

    @GetMapping("/suivi")
    @Operation(
            summary = "Consulter le suivi des envois SMS et appels (ADM-06)",
            description = "Affiche les compteurs par état, par fournisseur, les basculements vers BBG SMS et les incidents en cours."
    )
    public ResponseEntity<SuiviCommunicationsAdminResponse> consulterSuivi(
            @RequestParam(required = false) Long cspsId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant debut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fin
    ) {
        return ResponseEntity.ok(communicationAdminService.consulterSuivi(cspsId, debut, fin));
    }

    @PatchMapping("/incidents/{id}/resoudre")
    @Operation(summary = "Marquer un incident fournisseur comme résolu")
    public ResponseEntity<SuiviCommunicationsAdminResponse.IncidentFournisseurResponse> resoudreIncident(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser admin,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(communicationAdminService.resoudreIncident(id, admin, httpRequest.getRemoteAddr()));
    }

    @PostMapping("/simulation-panne")
    @Operation(
            summary = "Simuler une panne fournisseur en mode dev/test (interdit en prod)",
            description = "Permet de tester ou démontrer le basculement automatique Orange SMS -> BBG SMS et l'alerte ADM-06."
    )
    public ResponseEntity<Map<String, Object>> simulerPanne(
            @Valid @RequestBody SimulerPanneFournisseurRequest request
    ) {
        communicationAdminService.configurerSimulationPanne(request);
        return ResponseEntity.ok(Map.of(
                "fournisseur", request.fournisseur(),
                "panneSimulee", request.panneActive()
        ));
    }
}
