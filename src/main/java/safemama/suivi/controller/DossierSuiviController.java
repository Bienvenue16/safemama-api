package safemama.suivi.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import safemama.security.config.AuthenticatedUser;
import safemama.suivi.dto.CreateDossierSuiviRequest;
import safemama.suivi.dto.DossierSuiviResponse;
import safemama.suivi.dto.RapportDossierSuiviResponse;
import safemama.suivi.dto.UpdateDossierSuiviRequest;
import safemama.suivi.service.DossierSuiviExportService;
import safemama.suivi.service.DossierSuiviService;

@RestController
@RequestMapping("/api/v1/patientes/{patienteId}/dossier-suivi")
@RequiredArgsConstructor
@PreAuthorize("hasRole('AGENT_SANTE')")
@Tag(name = "Suivi CPN/PEV — Dossier de suivi", description = "Gestion du dossier de suivi (structure, rapport, exports PDF/Excel)")
@SecurityRequirement(name = "bearerAuth")
public class DossierSuiviController {

    private static final MediaType TYPE_EXCEL = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    );

    private final DossierSuiviService dossierSuiviService;
    private final DossierSuiviExportService exportService;

    @PostMapping
    @Operation(summary = "Créer le dossier de suivi d'une patiente")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Dossier créé"),
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "403", description = "Accès refusé"),
            @ApiResponse(responseCode = "404", description = "Patiente introuvable"),
    })
    public ResponseEntity<DossierSuiviResponse> creerDossier(
            @PathVariable Long patienteId,
            @Valid @RequestBody CreateDossierSuiviRequest request,
            @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        DossierSuiviResponse response = dossierSuiviService.creerDossier(
                patienteId, request, principal
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping
    @Operation(summary = "Modifier la date de référence du dossier")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dossier mis à jour"),
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "403", description = "Accès refusé"),
            @ApiResponse(responseCode = "404", description = "Dossier introuvable"),
    })
    public ResponseEntity<DossierSuiviResponse> modifierDateReference(
            @PathVariable Long patienteId,
            @Valid @RequestBody UpdateDossierSuiviRequest request,
            @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        return ResponseEntity.ok(
                dossierSuiviService.modifierDateReference(
                        patienteId, request, principal
                )
        );
    }

    @GetMapping
    @Operation(summary = "Consulter le dossier de suivi")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dossier de suivi"),
            @ApiResponse(responseCode = "403", description = "Accès refusé"),
            @ApiResponse(responseCode = "404", description = "Dossier introuvable"),
    })
    public ResponseEntity<DossierSuiviResponse> consulterDossier(
            @PathVariable Long patienteId,
            @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        return ResponseEntity.ok(
                dossierSuiviService.consulterDossier(patienteId, principal)
        );
    }

    @GetMapping("/rapport")
    @Operation(summary = "Générer le rapport consolidé du dossier de suivi")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Rapport consolidé"),
            @ApiResponse(responseCode = "403", description = "Accès refusé"),
            @ApiResponse(responseCode = "404", description = "Dossier introuvable"),
    })
    public ResponseEntity<RapportDossierSuiviResponse> genererRapport(
            @PathVariable Long patienteId,
            @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        return ResponseEntity.ok(
                dossierSuiviService.genererRapport(patienteId, principal)
        );
    }

    @GetMapping(value = "/export/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "Exporter le dossier de suivi en PDF")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Fichier PDF"),
            @ApiResponse(responseCode = "403", description = "Accès refusé"),
            @ApiResponse(responseCode = "404", description = "Dossier introuvable"),
    })
    public ResponseEntity<byte[]> exporterPdf(
            @PathVariable Long patienteId,
            @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        byte[] contenu = exportService.exporterPdf(patienteId, principal);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"dossier-suivi-" + patienteId + ".pdf\""
                )
                .contentLength(contenu.length)
                .body(contenu);
    }

    @GetMapping(value = "/export/excel", produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    @Operation(summary = "Exporter le dossier de suivi en Excel (XLSX)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Fichier Excel"),
            @ApiResponse(responseCode = "403", description = "Accès refusé"),
            @ApiResponse(responseCode = "404", description = "Dossier introuvable"),
    })
    public ResponseEntity<byte[]> exporterExcel(
            @PathVariable Long patienteId,
            @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        byte[] contenu = exportService.exporterExcel(patienteId, principal);

        return ResponseEntity.ok()
                .contentType(TYPE_EXCEL)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"dossier-suivi-" + patienteId + ".xlsx\""
                )
                .contentLength(contenu.length)
                .body(contenu);
    }
}
