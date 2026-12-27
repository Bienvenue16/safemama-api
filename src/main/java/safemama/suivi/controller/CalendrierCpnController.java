
package safemama.suivi.controller;

import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import safemama.security.config.AuthenticatedUser;
import safemama.suivi.dto.AjouterCpnSupplementaireRequest;
import safemama.suivi.dto.EcheanceSuiviResponse;
import safemama.suivi.service.CalendrierCpnService;

@RestController
@RequestMapping("/api/suivi/dossiers/{dossierId}/calendrier-cpn")
@RequiredArgsConstructor
@PreAuthorize("hasRole('AGENT_SANTE')")
public class CalendrierCpnController {

    private final CalendrierCpnService calendrierCpnService;

    @PostMapping("/generer")
    @ResponseStatus(HttpStatus.CREATED)
    public List<EcheanceSuiviResponse> generer(
            @PathVariable Long dossierId,
            @AuthenticationPrincipal AuthenticatedUser principal) {

        return calendrierCpnService
                .genererCalendrierParId(dossierId, principal)
                .stream()
                .map(echeance -> new EcheanceSuiviResponse(
                        echeance.getId(),
                        echeance.getDossier().getId(),
                        null,
                        echeance.getCategorie(),
                        echeance.getCode(),
                        echeance.getDateDebut(),
                        echeance.getDateFin(),
                        echeance.getStatut(),
                        echeance.getDateRealisation()
                ))
                .toList();
    }

    @PostMapping("/supplementaires")
    @ResponseStatus(HttpStatus.CREATED)
    public EcheanceSuiviResponse ajouter(
            @PathVariable Long dossierId,
            @Valid @RequestBody AjouterCpnSupplementaireRequest request,
            @AuthenticationPrincipal AuthenticatedUser principal) {

        return calendrierCpnService.ajouterCpnSupplementaire(
                dossierId,
                request.code(),
                request.datePrevue(),
                principal
        );
    }
}
