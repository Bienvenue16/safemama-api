
package safemama.suivi.dto;

import java.util.List;

public record RapportDossierSuiviResponse(

        DossierSuiviResponse dossier,

        List<ConsultationResponse> consultations,

        List<EcheanceSuiviResponse> echeances,

        List<VaccinationResponse> vaccinations,

        List<NourrissonRapportResponse> nourrissons

) {
}
