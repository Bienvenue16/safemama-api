
package safemama.suivi.dto;

import java.util.List;

import safemama.patiente.dto.NourrissonResponse;

public record NourrissonRapportResponse(

        NourrissonResponse nourrisson,

        List<EcheanceSuiviResponse> calendrierPev,

        List<VaccinationResponse> vaccinationsPev

) {
}
