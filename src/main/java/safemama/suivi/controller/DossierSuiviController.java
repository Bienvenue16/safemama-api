
package safemama.suivi.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import safemama.suivi.dto.UpdateDossierSuiviRequest;

import safemama.security.config.AuthenticatedUser;
import safemama.suivi.dto.CreateDossierSuiviRequest;
import safemama.suivi.dto.DossierSuiviResponse;
import safemama.suivi.dto.RapportDossierSuiviResponse;
import safemama.suivi.service.DossierSuiviService;

@RestController
@RequestMapping("/api/patientes/{patienteId}/dossier-suivi")
@RequiredArgsConstructor
@PreAuthorize("hasRole('AGENT_SANTE')")
public class DossierSuiviController {

    private final DossierSuiviService dossierSuiviService;

    @PostMapping
    public ResponseEntity<DossierSuiviResponse> creerDossier(
            @PathVariable Long patienteId,
            @Valid @RequestBody CreateDossierSuiviRequest request) {

        DossierSuiviResponse response =
                dossierSuiviService.creerDossier(patienteId, request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }


    @PutMapping
public ResponseEntity<DossierSuiviResponse> modifierDateReference(
        @PathVariable Long patienteId,
        @Valid @RequestBody UpdateDossierSuiviRequest request) {

    return ResponseEntity.ok(
            dossierSuiviService.modifierDateReference(
                    patienteId,
                    request
            )
    );
}
    @GetMapping
    public ResponseEntity<DossierSuiviResponse> consulterDossier(
            @PathVariable Long patienteId) {

        DossierSuiviResponse response =
                dossierSuiviService.consulterDossier(patienteId);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/rapport")
    public ResponseEntity<RapportDossierSuiviResponse> genererRapport(
            @PathVariable Long patienteId,
            @AuthenticationPrincipal AuthenticatedUser principal) {

        RapportDossierSuiviResponse rapport =
                dossierSuiviService.genererRapport(patienteId, principal);

        return ResponseEntity.ok(rapport);
    }
}
