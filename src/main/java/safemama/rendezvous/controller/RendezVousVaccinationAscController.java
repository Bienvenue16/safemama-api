package safemama.rendezvous.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import safemama.common.exception.ForbiddenAccessException;
import safemama.rendezvous.dto.BilanAscRequest;
import safemama.rendezvous.dto.GroupeVaccinalResume;
import safemama.rendezvous.entity.BilanVisiteAsc;
import safemama.rendezvous.entity.RendezVous;
import safemama.rendezvous.service.RendezVousVaccinationAscService;
import safemama.security.config.AuthenticatedUser;

@RestController
@RequestMapping("/api/v1/rendezvous")
@PreAuthorize("hasAnyRole('ADMIN','AGENT_SANTE','ASC')")
@Tag(name = "Rendez-vous & Visites ASC", description = "Confirmations de rendez-vous, groupes vaccinaux, rattrapage et transmissions ASC")
@SecurityRequirement(name = "bearerAuth")
public class RendezVousVaccinationAscController {

    private final RendezVousVaccinationAscService service;

    public RendezVousVaccinationAscController(RendezVousVaccinationAscService service) {
        this.service = service;
    }

    @PostMapping("/{id}/confirmer")
    @Operation(summary = "Confirmer (ou annuler) la présence d'un rendez-vous")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Rendez-vous mis à jour"),
            @ApiResponse(responseCode = "404", description = "Rendez-vous introuvable"),
    })
    public ResponseEntity<RendezVous> confirmer(
            @PathVariable Long id,
            @RequestParam(defaultValue = "true") boolean jointe) {
        return ResponseEntity.ok(service.confirmerPresence(id, jointe));
    }

    @GetMapping("/vaccination/groupe")
    @Operation(summary = "Filtrer le groupe vaccinal d'un CSPS")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Groupe vaccinal filtré"),
            @ApiResponse(responseCode = "403", description = "Accès refusé pour ce CSPS"),
    })
    public ResponseEntity<GroupeVaccinalResume> groupeVaccinal(
            @RequestParam Long cspsId,
            @RequestParam(required = false) String typeVaccin,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFin,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        verifierPerimetreCsps(currentUser, cspsId);
        return ResponseEntity.ok(service.filtrerGroupeVaccinal(cspsId, typeVaccin, dateDebut, dateFin));
    }

    @PostMapping("/{id}/rattrapage")
    @Operation(summary = "Planifier un rattrapage vaccinal")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Rattrapage planifié"),
            @ApiResponse(responseCode = "404", description = "Rendez-vous introuvable"),
    })
    public ResponseEntity<RendezVous> rattrapage(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateObservation) {
        LocalDate ref = (dateObservation != null) ? dateObservation : LocalDate.now();
        return ResponseEntity.ok(service.planifierRattrapage(id, ref));
    }

    @GetMapping("/asc/non-jointes")
    @Operation(summary = "Lister les rendez-vous non jointes d'un CSPS")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des non jointes"),
            @ApiResponse(responseCode = "403", description = "Accès refusé pour ce CSPS"),
    })
    public ResponseEntity<List<RendezVous>> nonJointes(
            @RequestParam Long cspsId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        verifierPerimetreCsps(currentUser, cspsId);
        return ResponseEntity.ok(service.listerNonJointes(cspsId));
    }

    @PostMapping("/asc/transmettre")
    @Operation(summary = "Transmettre les non jointes à l'agent ASC")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Nombre de dossiers transmis"),
            @ApiResponse(responseCode = "403", description = "Accès refusé pour ce CSPS"),
    })
    public ResponseEntity<Map<String, Object>> transmettre(
            @RequestParam Long cspsId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        verifierPerimetreCsps(currentUser, cspsId);
        int count = service.transmettreNonJointesAsc(cspsId);
        return ResponseEntity.ok(Map.of("cspsId", cspsId, "dossiersTransmis", count));
    }

    @PostMapping("/{id}/bilan")
    @Operation(summary = "Enregistrer le bilan de visite ASC d'un rendez-vous")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Bilan enregistré"),
            @ApiResponse(responseCode = "403", description = "Accès refusé pour cet ASC"),
            @ApiResponse(responseCode = "404", description = "Rendez-vous introuvable"),
    })
    public ResponseEntity<BilanVisiteAsc> bilanAsc(
            @PathVariable Long id,
            @RequestBody BilanAscRequest req,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        if (currentUser != null && !currentUser.isAdmin() && req.ascId() != null
                && !req.ascId().equals(currentUser.id())) {
            throw new ForbiddenAccessException("Accès refusé pour cet ASC");
        }
        return ResponseEntity.ok(service.enregistrerBilanAsc(id, req));
    }

    private void verifierPerimetreCsps(AuthenticatedUser currentUser, Long cspsId) {
        if (currentUser == null || !currentUser.canAccessCsps(cspsId)) {
            throw new ForbiddenAccessException("Accès refusé pour le CSPS " + cspsId);
        }
    }

    @GetMapping
    @Operation(summary = "Lister les rendez-vous d'un CSPS", description = "Retourne les rendez-vous du CSPS de l'agent (ou ?cspsId= pour l'admin), filtrés optionnellement par période")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des rendez-vous"),
            @ApiResponse(responseCode = "403", description = "Accès refusé pour ce CSPS"),
    })
    public ResponseEntity<List<safemama.rendezvous.dto.RendezVousListItemDTO>> lister(
            @RequestParam(required = false) Long cspsId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFin,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        Long effectiveCspsId;
        if (currentUser != null && currentUser.isAdmin()) {
            effectiveCspsId = cspsId; // null → tous les rendez-vous
        } else {
            if (currentUser == null || currentUser.cspsId() == null) {
                return ResponseEntity.ok(List.of());
            }
            effectiveCspsId = currentUser.cspsId();
        }
        return ResponseEntity.ok(service.listerRendezVous(effectiveCspsId, dateDebut, dateFin));
    }
}
