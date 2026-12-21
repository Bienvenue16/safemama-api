package safemama.admin.controller;

import java.time.Instant;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import safemama.admin.dto.StatistiquesGeneralesResponse;
import safemama.admin.service.StatistiquesService;

/**
 * Endpoint des statistiques générales anonymisées (ADM-05).
 */
@RestController
@RequestMapping("/api/v1/admin/statistiques")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Administration - Statistiques", description = "Indicateurs généraux sans données nominatives (ADM-05)")
public class AdminStatistiquesController {

    private final StatistiquesService statistiquesService;

    @GetMapping
    @Operation(summary = "Consulter les statistiques générales", description = "Filtrables par CSPS et par période (ISO-8601)")
    public ResponseEntity<StatistiquesGeneralesResponse> consulter(
            @RequestParam(required = false) Long cspsId,
            @RequestParam(required = false) Instant debut,
            @RequestParam(required = false) Instant fin
    ) {
        return ResponseEntity.ok(statistiquesService.consulter(cspsId, debut, fin));
    }
}