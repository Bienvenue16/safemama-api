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
import safemama.suivi.dto.EnregistrerVaccinationRequest;
import safemama.suivi.dto.VaccinationResponse;
import safemama.suivi.service.VaccinationService;

@RestController
@RequestMapping("/api/v1/suivi/echeances")
@RequiredArgsConstructor
@PreAuthorize("hasRole('AGENT_SANTE')")
@Tag(name = "Suivi CPN/PEV — Vaccinations", description = "Enregistrement et historique des vaccinations (VAT/PEV)")
@SecurityRequirement(name = "bearerAuth")
public class VaccinationController {

    private final VaccinationService vaccinationService;

    @PostMapping("/{echeanceId}/vaccination")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Enregistrer une vaccination sur une échéance")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Vaccination enregistrée"),
            @ApiResponse(responseCode = "400", description = "Date invalide / échéance annulée ou déjà réalisée"),
            @ApiResponse(responseCode = "403", description = "Accès refusé pour ce CSPS"),
            @ApiResponse(responseCode = "404", description = "Échéance introuvable"),
    })
    public VaccinationResponse enregistrer(
            @PathVariable Long echeanceId,
            @Valid @RequestBody EnregistrerVaccinationRequest request,
            @AuthenticationPrincipal AuthenticatedUser principal) {

        return vaccinationService.enregistrer(echeanceId, request, principal);
    }

    @GetMapping("/dossiers/{dossierId}/vaccinations")
    @Operation(summary = "Historique des vaccinations VAT d'un dossier")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Historique des vaccinations"),
            @ApiResponse(responseCode = "403", description = "Accès refusé pour ce CSPS"),
            @ApiResponse(responseCode = "404", description = "Dossier introuvable"),
    })
    public List<VaccinationResponse> consulterHistoriqueDossier(
            @PathVariable Long dossierId,
            @AuthenticationPrincipal AuthenticatedUser principal) {

        return vaccinationService.consulterHistoriqueDossier(dossierId, principal);
    }

    @GetMapping("/nourrissons/{nourrissonId}/vaccinations")
    @Operation(summary = "Historique des vaccinations PEV d'un nourrisson")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Historique des vaccinations"),
            @ApiResponse(responseCode = "403", description = "Accès refusé pour ce CSPS"),
            @ApiResponse(responseCode = "404", description = "Nourrisson introuvable"),
    })
    public List<VaccinationResponse> consulterHistoriqueNourrisson(
            @PathVariable Long nourrissonId,
            @AuthenticationPrincipal AuthenticatedUser principal) {

        return vaccinationService.consulterHistoriqueNourrisson(nourrissonId, principal);
    }
}
