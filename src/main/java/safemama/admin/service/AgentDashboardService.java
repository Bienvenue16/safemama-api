package safemama.admin.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import safemama.Entity.Consultation;
import safemama.Entity.DossierSuivi;
import safemama.Entity.Patiente;
import safemama.Repository.ConsultationRepository;
import safemama.Repository.PatienteRepository;
import safemama.admin.dto.AgentDashboardResponse;
import safemama.chatbot.model.MessageEducatif;
import safemama.chatbot.repository.MessageEducatifRepository;
import safemama.rendezvous.entity.RendezVous;
import safemama.rendezvous.repository.RendezVousRepository;

/**
 * Service du tableau de bord AGENT_SANTE (kpi + consultations du jour + alertes).
 *
 * <p>Toutes les valeurs sont calculées en base — aucune donnée n'est inventée.</p>
 */
@Service
@RequiredArgsConstructor
public class AgentDashboardService {

    private final PatienteRepository patienteRepository;
    private final ConsultationRepository consultationRepository;
    private final MessageEducatifRepository messageEducatifRepository;
    private final RendezVousRepository rendezVousRepository;

    /**
     * Concatène les indicateurs du CSPS (ou toutes patientes si cspsId null — admin).
     */
    @Transactional(readOnly = true)
    public AgentDashboardResponse construireDashboard(Long cspsId, java.util.Locale locale) {
        LocalDate aujourdhui = LocalDate.now();

        long patientesCount;
        if (cspsId != null) {
            patientesCount = patienteRepository.findByCspsId(cspsId).size();
        } else {
            patientesCount = patienteRepository.count();
        }

        List<Consultation> consultationsDuJour = cspsId != null
                ? consultationRepository.findByDossierPatienteCspsIdAndDateConsultation(cspsId, aujourdhui)
                : consultationRepository.findAll().stream()
                        .filter(c -> aujourdhui.equals(c.getDateConsultation()))
                        .toList();

        List<AgentDashboardResponse.ConsultationDuJourDTO> duJour = consultationsDuJour.stream()
                .sorted(Comparator.comparing(Consultation::getDateConsultation, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(c -> {
                    Patiente p = c.getDossier() != null && c.getDossier().getPatiente() != null
                            ? c.getDossier().getPatiente() : null;
                    return new AgentDashboardResponse.ConsultationDuJourDTO(
                            c.getId(),
                            p != null ? p.getPrenom() : null,
                            p != null ? p.getNom() : null,
                            c.getTypeConsultation() != null ? c.getTypeConsultation().name() : null,
                            c.getObservations(),
                            c.getDateConsultation() != null ? c.getDateConsultation().toString() : null
                    );
                })
                .toList();

        long conseilsPublies = messageEducatifRepository.findAll().stream()
                .filter(MessageEducatif::isPublie)
                .count();

        List<AgentDashboardResponse.AlerteRecenteDTO> alertes = new ArrayList<>();
        if (cspsId != null) {
            List<RendezVous> vus = rendezVousRepository.findByCspsId(cspsId);
            LocalDateTime il30Jours = LocalDateTime.now().minusDays(30);
            java.util.Map<Long, Patiente> patientesParId = new java.util.HashMap<>();
            for (RendezVous r : vus) {
                if (r.getPatienteId() != null && !patientesParId.containsKey(r.getPatienteId())) {
                    patienteRepository.findById(r.getPatienteId()).ifPresent(p -> patientesParId.put(r.getPatienteId(), p));
                }
            }
            vus.stream()
                    .filter(RendezVous::isAlerteImmunite)
                    .filter(r -> r.getDateHeurePrevue() != null && !r.getDateHeurePrevue().isBefore(il30Jours))
                    .sorted(Comparator.comparing(RendezVous::getDateHeurePrevue).reversed())
                    .limit(10)
                    .forEach(r -> {
                        Patiente p = patientesParId.get(r.getPatienteId());
                        alertes.add(new AgentDashboardResponse.AlerteRecenteDTO(
                                r.getId(),
                                p != null ? p.getPrenom() : null,
                                p != null ? p.getNom() : null,
                                "CRITIQUE",
                                "Alerte immunité — rattrapage recommandé",
                                r.getDateHeurePrevue() != null ? r.getDateHeurePrevue().toString() : null
                        ));
                    });
        }

        return new AgentDashboardResponse(
                patientesCount,
                duJour.size(),
                conseilsPublies,
                duJour,
                alertes
        );
    }
}
