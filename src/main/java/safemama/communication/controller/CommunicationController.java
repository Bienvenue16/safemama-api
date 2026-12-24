package safemama.communication.controller;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import safemama.common.exception.ForbiddenAccessException;
import safemama.communication.config.CommunicationProperties;
import safemama.communication.dto.AlerteCritiqueAppelRequest;
import safemama.communication.dto.ExecutionLotResponse;
import safemama.communication.dto.ProgrammerChaineRappelRequest;
import safemama.communication.dto.ProgrammerChaineRappelResponse;
import safemama.communication.dto.RappelResponse;
import safemama.communication.dto.RetourAppelVocalRequest;
import safemama.communication.entity.StatutExecutionRappel;
import safemama.communication.service.RappelOrchestratorService;
import safemama.security.config.AuthenticatedUser;

/**
 * Endpoints opérationnels du Module 4 (Communication et rappels) :
 * - Programmation des chaînes SMS -> Appel (AGT-08 / PAT-03 / PAT-04 / ACC-01).
 * - Consultation et relance manuelle des rappels (cloisonnés par CSPS / anti-IDOR).
 * - Appel d'urgence sur alerte critique (Module 5 -> Module 4).
 * - Retour vocal DTMF (authentifié pour test/agent et webhook Plivo sécurisé par secret partagé).
 */
@RestController
@RequestMapping("/api/v1/communications")
@RequiredArgsConstructor
@Tag(name = "Communication & Rappels", description = "SMS Orange/BBG, appels vocaux Plivo, enchaînement et retours DTMF (Module 4)")
public class CommunicationController {

    private final RappelOrchestratorService orchestratorService;
    private final CommunicationProperties properties;

    @PostMapping("/chaines-rappel")
    @PreAuthorize("hasAnyRole('ADMIN', 'AGENT_SANTE')")
    @Operation(
            summary = "Programmer une chaîne de rappel (SMS puis appel vocal)",
            description = "Crée le SMS d'information (160 car. GSM-7, 08h-19h) puis l'appel vocal de confirmation lié (09h-18h)."
    )
    public ResponseEntity<ProgrammerChaineRappelResponse> programmerChaine(
            @Valid @RequestBody ProgrammerChaineRappelRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            HttpServletRequest httpRequest
    ) {
        ProgrammerChaineRappelResponse created = orchestratorService.programmerChaineRappel(
                request, currentUser, httpRequest.getRemoteAddr()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/rappels")
    @PreAuthorize("hasAnyRole('ADMIN', 'AGENT_SANTE')")
    @Operation(summary = "Lister les rappels (paginé, filtrable par CSPS, statut et rendez-vous)")
    public ResponseEntity<PagedModel<RappelResponse>> lister(
            @RequestParam(required = false) Long cspsId,
            @RequestParam(required = false) StatutExecutionRappel statut,
            @RequestParam(required = false) Long rendezVousId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize);
        return ResponseEntity.ok(new PagedModel<>(
                orchestratorService.rechercher(cspsId, statut, rendezVousId, pageable, currentUser)
        ));
    }

    @GetMapping("/rappels/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'AGENT_SANTE')")
    @Operation(summary = "Consulter un rappel par son identifiant")
    public ResponseEntity<RappelResponse> consulter(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(orchestratorService.consulter(id, currentUser));
    }

    @PostMapping("/executer-file")
    @PreAuthorize("hasAnyRole('ADMIN', 'AGENT_SANTE')")
    @Operation(
            summary = "Déclencher immédiatement un cycle du planificateur",
            description = "Traite les rappels arrivés à échéance dans les plages horaires autorisées (utile en démo ou urgence)."
    )
    public ResponseEntity<ExecutionLotResponse> executerFile() {
        return ResponseEntity.ok(orchestratorService.executerRappelsEligibles());
    }

    @PostMapping("/rappels/{id}/relancer")
    @PreAuthorize("hasAnyRole('ADMIN', 'AGENT_SANTE')")
    @Operation(summary = "Relancer manuellement un rappel en échec ou en attente")
    public ResponseEntity<RappelResponse> relancer(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(orchestratorService.relancerRappel(id, currentUser));
    }

    @PostMapping("/rappels/{id}/retour-appel")
    @PreAuthorize("hasAnyRole('ADMIN', 'AGENT_SANTE')")
    @Operation(
            summary = "Enregistrer un retour d'appel vocal (DTMF 1/2 ou non-réponse)",
            description = "Touche 1 = confirmé, Touche 2 = refusé, repondu=false = nouvelle tentative puis escalade accompagnant."
    )
    public ResponseEntity<RappelResponse> enregistrerRetourAppel(
            @PathVariable Long id,
            @RequestBody RetourAppelVocalRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(orchestratorService.traiterRetourAppelParId(id, request, currentUser));
    }

    @PatchMapping("/rendez-vous/{rendezVousId}/annuler")
    @PreAuthorize("hasAnyRole('ADMIN', 'AGENT_SANTE')")
    @Operation(summary = "Annuler les rappels en attente d'un rendez-vous déjà confirmé ou annulé")
    public ResponseEntity<Map<String, Integer>> annulerPourRendezVous(
            @PathVariable Long rendezVousId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        int annules = orchestratorService.annulerRappelsRendezVous(rendezVousId, currentUser);
        return ResponseEntity.ok(Map.of("rappelsAnnules", annules));
    }

    @PostMapping("/alertes-critiques/appel")
    @PreAuthorize("hasAnyRole('ADMIN', 'AGENT_SANTE')")
    @Operation(
            summary = "Déclencher un appel d'alerte critique (Module 5 -> Module 4)",
            description = "Lance un appel vocal immédiat sans aucun symptôme ni diagnostic (PAT-09)."
    )
    public ResponseEntity<RappelResponse> declencherAlerteCritique(
            @Valid @RequestBody AlerteCritiqueAppelRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        if (request.cspsId() != null && !currentUser.canAccessCsps(request.cspsId())) {
            throw new ForbiddenAccessException("Accès refusé aux alertes d'un autre CSPS");
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orchestratorService.declencherAppelAlerteCritique(request));
    }

    @PostMapping("/webhooks/plivo/dtmf")
    @Operation(
            summary = "Webhook Plivo de retour DTMF (sécurisé par en-tête X-SafeMama-Webhook-Secret)",
            description = "Appelé par Plivo lorsque la patiente appuie sur 1, 2 ou ne décroche pas."
    )
    public ResponseEntity<RappelResponse> webhookPlivoDtmf(
            @RequestHeader(name = "X-SafeMama-Webhook-Secret", required = false) String providedSecret,
            @RequestBody RetourAppelVocalRequest request
    ) {
        verifierSecretWebhook(providedSecret);
        return ResponseEntity.ok(orchestratorService.traiterWebhookPlivo(request));
    }

    private void verifierSecretWebhook(String providedSecret) {
        String expected = properties.webhookSecret();
        if (expected == null || expected.isBlank() || providedSecret == null) {
            throw new ForbiddenAccessException("En-tête de sécurité webhook manquant ou invalide");
        }
        boolean match = MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                providedSecret.getBytes(StandardCharsets.UTF_8)
        );
        if (!match) {
            throw new ForbiddenAccessException("En-tête de sécurité webhook manquant ou invalide");
        }
    }
}
