package safemama.patiente.controller;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import safemama.patiente.dto.CreateNourrissonRequest;
import safemama.patiente.dto.NourrissonResponse;
import safemama.patiente.service.NourrissonService;
import safemama.security.config.AuthenticatedUser;

@RestController
@RequestMapping("/api/v1/patientes/{mereId}/nourrissons")
@RequiredArgsConstructor
@PreAuthorize("hasRole('AGENT_SANTE')")
@Tag(name = "Nourrissons", description = "Inscription des nourrissons liés à une patiente")
@SecurityRequirement(name = "bearerAuth")
public class NourrissonController {

    private final NourrissonService nourrissonService;

    @PostMapping
    @Operation(summary = "Créer un nourrisson", description = "Encrée un nourrisson rattaché à la patiente")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Nourrisson activé"),
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "403", description = "Accès refusé"),
            @ApiResponse(responseCode = "404", description = "Patiente introuvable"),
    })
    public ResponseEntity<NourrissonResponse> creerNourrisson(
            @PathVariable Long mereId,
            @Valid @RequestBody CreateNourrissonRequest request,
            @AuthenticationPrincipal AuthenticatedUser utilisateurConnecte) {

        NourrissonResponse response = nourrissonService.creerNourrisson(
                mereId,
                request,
                utilisateurConnecte
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
}
