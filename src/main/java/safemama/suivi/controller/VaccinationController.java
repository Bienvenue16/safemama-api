
package safemama.suivi.controller;

import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import safemama.suivi.dto.EnregistrerVaccinationRequest;
import safemama.suivi.dto.VaccinationResponse;
import safemama.suivi.service.VaccinationService;

@RestController
@RequestMapping("/api/suivi/echeances")
@RequiredArgsConstructor
@PreAuthorize("hasRole('AGENT_SANTE')")
public class VaccinationController {

    private final VaccinationService vaccinationService;

    @PostMapping("/{echeanceId}/vaccination")
    @ResponseStatus(HttpStatus.CREATED)
    public VaccinationResponse enregistrer(
            @PathVariable Long echeanceId,
            @Valid @RequestBody EnregistrerVaccinationRequest request) {

        return vaccinationService.enregistrer(echeanceId, request);
    }

    @GetMapping("/dossiers/{dossierId}/vaccinations")
    public List<VaccinationResponse> consulterHistoriqueDossier(
            @PathVariable Long dossierId) {

        return vaccinationService.consulterHistoriqueDossier(dossierId);
    }

    @GetMapping("/nourrissons/{nourrissonId}/vaccinations")
    public List<VaccinationResponse> consulterHistoriqueNourrisson(
            @PathVariable Long nourrissonId) {

        return vaccinationService.consulterHistoriqueNourrisson(nourrissonId);
    }
}
