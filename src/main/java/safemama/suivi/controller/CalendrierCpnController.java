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
import safemama.suivi.dto.AjouterCpnSupplementaireRequest;
import safemama.suivi.dto.EcheanceSuiviResponse;
import safemama.suivi.service.CalendrierCpnService;

@RestController
@RequestMapping("/api/v1/suivi/dossiers/{dossierId}/calendrier-cpn")
@RequiredArgsConstructor
@PreAuthorize("hasRole('AGENT_SANTE')")
@Tag(name = "Suivi CPN/PEV — Calendrier", description = "Génération du calendrier CPN et ajout d'échéances supplémentaires")
@SecurityRequirement(name = "bearerAuth")
public class CalendrierCpnController {

    private final CalendrierCpnService calendrierCpnService;

    @PostMapping("/generer")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Générer le calendrier CPN du dossier")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Calendrier généré"),
            @ApiResponse(responseCode = "403", description = "Accès refusé pour ce CSPS"),
            @ApiResponse(responseCode = "404", description = "Dossier introuvable"),
    })
    public List<EcheanceSuiviResponse> generer(
            @PathVariable Long dossierId,
            @AuthenticationPrincipal AuthenticatedUser principal) {

        return calendrierCpnService
                .genererCalendrierParId(dossierId, principal)
                .stream()
                .map(echeance -> new EcheanceSuiviResponse(
                        echeance.getId(),
                        echeance.getDossier().getId(),
                        null,
                        echeance.getCategorie(),
                        echeance.getCode(),
                        echeance.getDateDebut(),
                        echeance.getDateFin(),
                        echeance.getStatut(),
                        echeance.getDateRealisation()
                ))
                .toList();
    }

    @PostMapping("/supplementaires")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ajouter une CPN supplémentaire")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "CPN supplémentaire ajoutée"),
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "403", description = "Accès refusé pour ce CSPS"),
            @ApiResponse(responseCode = "404", description = "Dossier introuvable"),
    })
    public EcheanceSuiviResponse ajouter(
            @PathVariable Long dossierId,
            @Valid @RequestBody AjouterCpnSupplementaireRequest request,
            @AuthenticationPrincipal AuthenticatedUser principal) {

        return calendrierCpnService.ajouterCpnSupplementaire(
                dossierId,
                request.code(),
                request.datePrevue(),
                principal
        );
    }
}
