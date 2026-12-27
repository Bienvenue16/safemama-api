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

import safemama.common.exception.ForbiddenAccessException;
import safemama.rendezvous.dto.BilanAscRequest;
import safemama.rendezvous.dto.GroupeVaccinalResume;
import safemama.rendezvous.entity.BilanVisiteAsc;
import safemama.rendezvous.entity.RendezVous;
import safemama.rendezvous.service.RendezVousVaccinationAscService;
import safemama.security.config.AuthenticatedUser;

@RestController
@RequestMapping("/api/v1/module3")
@PreAuthorize("hasAnyRole('ADMIN','AGENT_SANTE','ASC')")
public class RendezVousVaccinationAscController {

    private final RendezVousVaccinationAscService service;

    public RendezVousVaccinationAscController(RendezVousVaccinationAscService service) {
        this.service = service;
    }

    @PostMapping("/rendez-vous/{id}/confirmer")
    public ResponseEntity<RendezVous> confirmer(
            @PathVariable Long id,
            @RequestParam(defaultValue = "true") boolean jointe) {
        return ResponseEntity.ok(service.confirmerPresence(id, jointe));
    }

    @GetMapping("/vaccination/groupe")
    public ResponseEntity<GroupeVaccinalResume> groupeVaccinal(
            @RequestParam Long cspsId,
            @RequestParam(required = false) String typeVaccin,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFin,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        verifierPerimetreCsps(currentUser, cspsId);
        return ResponseEntity.ok(service.filtrerGroupeVaccinal(cspsId, typeVaccin, dateDebut, dateFin));
    }

    @PostMapping("/rendez-vous/{id}/rattrapage")
    public ResponseEntity<RendezVous> rattrapage(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateObservation) {
        LocalDate ref = (dateObservation != null) ? dateObservation : LocalDate.now();
        return ResponseEntity.ok(service.planifierRattrapage(id, ref));
    }

    @GetMapping("/asc/non-jointes")
    public ResponseEntity<List<RendezVous>> nonJointes(
            @RequestParam Long cspsId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        verifierPerimetreCsps(currentUser, cspsId);
        return ResponseEntity.ok(service.listerNonJointes(cspsId));
    }

    @PostMapping("/asc/transmettre")
    public ResponseEntity<Map<String, Object>> transmettre(
            @RequestParam Long cspsId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        verifierPerimetreCsps(currentUser, cspsId);
        int count = service.transmettreNonJointesAsc(cspsId);
        return ResponseEntity.ok(Map.of("cspsId", cspsId, "dossiersTransmis", count));
    }

    @PostMapping("/asc/rendez-vous/{id}/bilan")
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
}
