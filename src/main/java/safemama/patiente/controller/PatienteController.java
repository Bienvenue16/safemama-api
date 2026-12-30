package safemama.patiente.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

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
import safemama.patiente.dto.PatienteListeResponse;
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

    @PreAuthorize("hasAnyRole('AGENT_SANTE', 'ADMIN')")
    @GetMapping
    @Operation(summary = "Lister les patientes", description = "Récupère la liste des patientes du CSPS de l'agent (ou ?cspsId= pour l'admin)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des patientes"),
            @ApiResponse(responseCode = "403", description = "Accès refusé"),
    })
    public ResponseEntity<java.util.List<PatienteListeResponse>> lister(
            @RequestParam(required = false) Long cspsId,
            @AuthenticationPrincipal AuthenticatedUser utilisateurConnecte) {
        return ResponseEntity.ok(patienteService.lister(utilisateurConnecte, cspsId));
    }

    @PreAuthorize("hasAnyRole('AGENT_SANTE', 'ADMIN')")
    @GetMapping("/{id}")
    @Operation(summary = "Consulter une patiente", description = "Récupère le détail d'une patiente par son identifiant")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Détail de la patiente"),
            @ApiResponse(responseCode = "403", description = "Accès refusé"),
            @ApiResponse(responseCode = "404", description = "Patiente introuvable"),
    })
    public ResponseEntity<PatienteResponse> consulter(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser utilisateurConnecte) {
        return ResponseEntity.ok(patienteService.consulter(id, utilisateurConnecte));
    }
}
