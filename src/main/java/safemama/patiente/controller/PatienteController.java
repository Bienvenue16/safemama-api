package safemama.patiente.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import safemama.patiente.dto.CreatePatienteRequest;
import safemama.patiente.dto.PatienteResponse;
import safemama.patiente.service.PatienteService;
import safemama.security.config.AuthenticatedUser;

@RestController
@RequestMapping("/api/v1/patientes")
@RequiredArgsConstructor
@Tag(name = "Patientes", description = "Inscription et profil des patientes")
@SecurityRequirement(name = "bearerAuth")
public class PatienteController {

    private final PatienteService patienteService;

    @PreAuthorize("hasRole('AGENT_SANTE')")
    @PostMapping
    @Operation(summary = "Créer une patiente", description = "Encrée une patiente rattachée au CSPS de l'agent")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Patient activée"),
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "403", description = "Accès refusé"),
    })
    public ResponseEntity<PatienteResponse> creerPatiente(
            @Valid @RequestBody CreatePatienteRequest request,
            @AuthenticationPrincipal AuthenticatedUser utilisateurConnecte) {

        PatienteResponse response = patienteService.creerPatiente(
                request,
                utilisateurConnecte
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
}
