package safemama.admin.dto;

import java.util.List;

/**
 * Tableau de bord AGENT_SANTE — KPI réels du CSPS (aucun chiffre inventé).
 */
public record AgentDashboardResponse(
        long patientesSuivies,
        long consultationsAujourdHui,
        long conseilsPublies,
        List<ConsultationDuJourDTO> consultationsDuJour,
        List<AlerteRecenteDTO> alertesRecentes
) {
    /** Consultation du jour (dossier d'une patiente du CSPS). */
    public record ConsultationDuJourDTO(
            Long id,
            String patientePrenom,
            String patienteNom,
            String typeConsultation,
            String note,
            String heure
    ) {}

    /** Alerte récente (rendez-vous en alerte immunité, 30 derniers jours). */
    public record AlerteRecenteDTO(
            Long rendezVousId,
            String patientePrenom,
            String patienteNom,
            String gravite,
            String resume,
            String dateHeurePrevue
    ) {}
}
