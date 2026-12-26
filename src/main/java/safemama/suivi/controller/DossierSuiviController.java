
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

import safemama.security.config.AuthenticatedUser;
import safemama.suivi.dto.CreateDossierSuiviRequest;
import safemama.suivi.dto.DossierSuiviResponse;
import safemama.suivi.dto.RapportDossierSuiviResponse;
import safemama.suivi.dto.UpdateDossierSuiviRequest;
import safemama.suivi.service.DossierSuiviExportService;
import safemama.suivi.service.DossierSuiviService;

@RestController
@RequestMapping("/api/patientes/{patienteId}/dossier-suivi")
@RequiredArgsConstructor
@PreAuthorize("hasRole('AGENT_SANTE')")
public class DossierSuiviController {

    private static final MediaType TYPE_EXCEL = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    );

    private final DossierSuiviService dossierSuiviService;
    private final DossierSuiviExportService exportService;

    @PostMapping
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
    public ResponseEntity<DossierSuiviResponse> consulterDossier(
            @PathVariable Long patienteId,
            @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        return ResponseEntity.ok(
                dossierSuiviService.consulterDossier(patienteId, principal)
        );
    }

    @GetMapping("/rapport")
    public ResponseEntity<RapportDossierSuiviResponse> genererRapport(
            @PathVariable Long patienteId,
            @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        return ResponseEntity.ok(
                dossierSuiviService.genererRapport(patienteId, principal)
        );
    }

    @GetMapping(value = "/export/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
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
