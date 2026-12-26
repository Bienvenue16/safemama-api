package safemama.communication.dto;

import java.time.Instant;
import java.util.List;

import safemama.communication.entity.FournisseurCommunication;

/**
 * Tableau de bord administrateur du suivi des envois SMS/Appels et de la santé des fournisseurs (ADM-06 / ENF-19).
 */
public record SuiviCommunicationsAdminResponse(
        String modeExecution,
        long programmes,
        long enCours,
        long envoyes,
        long echecs,
        long annules,
        long total,
        long envoisOrangeSms,
        long envoisBbgSms,
        long envoisPlivoVoice,
        long basculementsSecours,
        long incidentsNonResolus,
        boolean alerteIncidentFournisseur,
        List<StatutFournisseurResponse> fournisseurs,
        List<IncidentFournisseurResponse> derniersIncidents
) {

    public record StatutFournisseurResponse(
            FournisseurCommunication fournisseur,
            boolean actif,
            boolean secours,
            boolean incidentOuvert,
            boolean panneSimulee
    ) {
    }

    public record IncidentFournisseurResponse(
            Long id,
            FournisseurCommunication fournisseurPrincipal,
            FournisseurCommunication fournisseurSecours,
            Long rappelId,
            boolean basculementReussi,
            String messageErreur,
            boolean resolu,
            Instant dateIncident,
            Instant dateResolution
    ) {
    }
}
