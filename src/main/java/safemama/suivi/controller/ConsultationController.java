package safemama.suivi.controller;

import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import safemama.security.config.AuthenticatedUser;
import safemama.suivi.dto.ConsultationResponse;
import safemama.suivi.dto.EnregistrerConsultationRequest;
import safemama.suivi.service.ConsultationService;

@RestController
@RequestMapping("/api/v1/suivi/dossiers/{dossierId}/consultations")
@RequiredArgsConstructor
@PreAuthorize("hasRole('AGENT_SANTE')")
@Tag(name = "Suivi CPN/PEV — Consultations", description = "Enregistrement et historique des consultations CPN")
@SecurityRequirement(name = "bearerAuth")
public class ConsultationController {

    private final ConsultationService consultationService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Enregistrer une consultation CPN")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Consultation enregistrée"),
            @ApiResponse(responseCode = "400", description = "Données invalides ou doublon"),
            @ApiResponse(responseCode = "403", description = "Accès refusé pour ce CSPS"),
            @ApiResponse(responseCode = "404", description = "Dossier ou échéance introuvable"),
    })
    public ConsultationResponse enregistrer(
            @PathVariable Long dossierId,
            @Valid @RequestBody EnregistrerConsultationRequest request,
            @AuthenticationPrincipal AuthenticatedUser principal) {

        return consultationService.enregistrer(
                dossierId,
                request,
                principal
        );
    }

    @GetMapping
    @Operation(summary = "Historique des consultations d'un dossier")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Historique des consultations"),
            @ApiResponse(responseCode = "403", description = "Accès refusé pour ce CSPS"),
            @ApiResponse(responseCode = "404", description = "Dossier introuvable"),
    })
    public List<ConsultationResponse> consulterHistorique(
            @PathVariable Long dossierId,
            @AuthenticationPrincipal AuthenticatedUser principal) {

        return consultationService.consulterHistorique(
                dossierId,
                principal
        );
    }
}
