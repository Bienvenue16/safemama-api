
package safemama.suivi.controller;

import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import safemama.security.config.AuthenticatedUser;
import safemama.suivi.dto.ConsultationResponse;
import safemama.suivi.dto.EnregistrerConsultationRequest;
import safemama.suivi.service.ConsultationService;

@RestController
@RequestMapping("/api/suivi/dossiers/{dossierId}/consultations")
@RequiredArgsConstructor
@PreAuthorize("hasRole('AGENT_SANTE')")
public class ConsultationController {

    private final ConsultationService consultationService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConsultationResponse enregistrer(
            @PathVariable Long dossierId,
            @Valid @RequestBody EnregistrerConsultationRequest request,
            @AuthenticationPrincipal AuthenticatedUser principal) {

        return consultationService.enregistrer(
                dossierId,
                request,
                principal
        );
    }

    @GetMapping
    public List<ConsultationResponse> consulterHistorique(
            @PathVariable Long dossierId,
            @AuthenticationPrincipal AuthenticatedUser principal) {

        return consultationService.consulterHistorique(
                dossierId,
                principal
        );
    }
}
