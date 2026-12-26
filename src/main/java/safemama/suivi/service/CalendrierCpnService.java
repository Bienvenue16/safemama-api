
package safemama.suivi.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import safemama.Entity.Consultation;
import safemama.Entity.DossierSuivi;
import safemama.Entity.TypeConsultation;
import safemama.Entity.TypeDateReference;
import safemama.Repository.ConsultationRepository;
import safemama.Repository.DossierSuiviRepository;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ForbiddenAccessException;
import safemama.common.exception.ResourceNotFoundException;
import safemama.security.config.AuthenticatedUser;
import safemama.security.entity.Role;
import safemama.suivi.dto.EcheanceSuiviResponse;
import safemama.suivi.entity.CategorieEcheance;
import safemama.suivi.entity.EcheanceSuivi;
import safemama.suivi.entity.StatutEcheance;
import safemama.suivi.repository.EcheanceSuiviRepository;

@Service
@RequiredArgsConstructor
public class CalendrierCpnService {

    private final EcheanceSuiviRepository echeanceSuiviRepository;
    private final DossierSuiviRepository dossierSuiviRepository;
    private final ConsultationRepository consultationRepository;

    private static final List<RegleCpn> REGLES_CPN = List.of(
            new RegleCpn("CPN1", 12, 16),
            new RegleCpn("CPN2", 20, 24),
            new RegleCpn("CPN3", 28, 32),
            new RegleCpn("CPN4", 37, 37)
    );

    /**
     * Génère le calendrier CPN après vérification
     * du rôle et du périmètre CSPS.
     */
    @Transactional
    public List<EcheanceSuivi> genererCalendrierParId(
            Long dossierId,
            AuthenticatedUser principal) {

        DossierSuivi dossier = dossierSuiviRepository.findById(dossierId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Dossier de suivi introuvable."
                ));

        verifierAccesCsps(principal, dossier);

        return genererCalendrier(dossier);
    }

    /**
     * Génère automatiquement les quatre échéances CPN.
     * Méthode interne utilisée après vérification des droits
     * par le service appelant.
     */
    public List<EcheanceSuivi> genererCalendrier(DossierSuivi dossier) {

        if (dossier == null || dossier.getId() == null) {
            throw new BusinessException(
                    "Le dossier de suivi est obligatoire."
            );
        }

        if (dossier.getTypeDateReference()
                == TypeDateReference.NAISSANCE_BEBE
                || dossier.getDateDernieresRegles() == null) {

            throw new BusinessException(
                    "Une date des dernières règles est nécessaire pour générer les CPN."
            );
        }

        List<EcheanceSuivi> existantes =
                echeanceSuiviRepository
                        .findByDossierIdOrderByDateDebutAsc(
                                dossier.getId()
                        );

        if (existantes.stream()
                .anyMatch(e -> e.getCategorie() == CategorieEcheance.CPN)) {

            throw new BusinessException(
                    "Le calendrier CPN existe déjà pour ce dossier."
            );
        }

        List<EcheanceSuivi> echeances = REGLES_CPN.stream()
                .map(regle -> creerEcheance(dossier, regle))
                .toList();

        return echeanceSuiviRepository.saveAll(echeances);
    }

    /**
     * Recalcule les échéances CPN1 à CPN4 après modification
     * de la date des dernières règles.
     *
     * Les échéances réalisées ou annulées sont conservées.
     * Les CPN5 à CPN8 ne sont jamais modifiées.
     */
    @Transactional
    public List<EcheanceSuivi> recalculerCalendrier(
            DossierSuivi dossier) {

        if (dossier == null || dossier.getId() == null) {
            throw new BusinessException(
                    "Le dossier de suivi est obligatoire."
            );
        }

        if (dossier.getDateDernieresRegles() == null) {
            throw new BusinessException(
                    "La date des dernières règles est nécessaire pour recalculer le calendrier CPN."
            );
        }

        List<Consultation> consultations =
                consultationRepository
                        .findByDossierIdOrderByDateConsultationDesc(
                                dossier.getId()
                        );

        List<EcheanceSuivi> echeancesRecalculees =
                new ArrayList<>();

        for (RegleCpn regle : REGLES_CPN) {

            EcheanceSuivi echeance = echeanceSuiviRepository
                    .findByDossierIdAndCode(
                            dossier.getId(),
                            regle.code()
                    )
                    .orElse(null);

            if (echeance == null) {
                echeance = creerEcheance(dossier, regle);

                echeancesRecalculees.add(
                        echeanceSuiviRepository.save(echeance)
                );

                continue;
            }

            // Ne jamais déplacer une échéance déjà réalisée ou annulée.
            if (echeance.getStatut() == StatutEcheance.REALISEE
                    || echeance.getStatut() == StatutEcheance.ANNULEE) {

                echeancesRecalculees.add(echeance);
                continue;
            }

            // Préserver les anciennes consultations CPN non liées
            // à une échéance.
            Consultation consultationExistante = null;

            LocalDate ancienneDateDebut = echeance.getDateDebut();
            LocalDate ancienneDateFin = echeance.getDateFin();

            for (Consultation consultation : consultations) {

                if (consultation.getTypeConsultation()
                        != TypeConsultation.CPN) {
                    continue;
                }

                if (consultation.getEcheance() != null) {
                    continue;
                }

                LocalDate dateConsultation =
                        consultation.getDateConsultation();

                if (dateConsultation == null
                        || ancienneDateDebut == null
                        || ancienneDateFin == null) {
                    continue;
                }

                if (!dateConsultation.isBefore(ancienneDateDebut)
                        && !dateConsultation.isAfter(ancienneDateFin)) {

                    consultationExistante = consultation;
                    break;
                }
            }

            if (consultationExistante != null) {

                echeance.setStatut(StatutEcheance.REALISEE);
                echeance.setDateRealisation(
                        consultationExistante.getDateConsultation()
                );

                echeancesRecalculees.add(
                        echeanceSuiviRepository.save(echeance)
                );

                continue;
            }

            // Recalcul des dates à partir des dernières règles.
            LocalDate nouvelleDateDebut =
                    dossier.getDateDernieresRegles()
                            .plusWeeks(regle.semaineDebut());

            LocalDate nouvelleDateFin =
                    dossier.getDateDernieresRegles()
                            .plusWeeks(regle.semaineFin());

            echeance.setDateDebut(nouvelleDateDebut);
            echeance.setDateFin(nouvelleDateFin);
            echeance.setStatut(StatutEcheance.A_VENIR);
            echeance.setDateRealisation(null);

            echeancesRecalculees.add(
                    echeanceSuiviRepository.save(echeance)
            );
        }

        return echeancesRecalculees;
    }

    /**
     * Ajoute manuellement une échéance CPN supplémentaire.
     * Seules les CPN5 à CPN8 sont acceptées.
     */
    @Transactional
    public EcheanceSuiviResponse ajouterCpnSupplementaire(
            Long dossierId,
            String code,
            LocalDate datePrevue,
            AuthenticatedUser principal) {

        DossierSuivi dossier = dossierSuiviRepository.findById(dossierId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Dossier de suivi introuvable."
                ));

        verifierAccesCsps(principal, dossier);

        if (code == null || !code.matches("CPN[5-8]")) {
            throw new BusinessException(
                    "Le code doit être CPN5, CPN6, CPN7 ou CPN8."
            );
        }

        if (datePrevue == null) {
            throw new BusinessException(
                    "La date prévue de consultation est obligatoire."
            );
        }

        boolean existe = echeanceSuiviRepository
                .findByDossierIdAndCode(dossierId, code)
                .isPresent();

        if (existe) {
            throw new BusinessException(
                    "Cette échéance CPN existe déjà."
            );
        }

        EcheanceSuivi echeance = EcheanceSuivi.builder()
                .dossier(dossier)
                .categorie(CategorieEcheance.CPN)
                .code(code)
                .dateDebut(datePrevue)
                .dateFin(datePrevue)
                .statut(StatutEcheance.A_VENIR)
                .build();

        EcheanceSuivi enregistree =
                echeanceSuiviRepository.save(echeance);

        return new EcheanceSuiviResponse(
                enregistree.getId(),
                dossier.getId(),
                null,
                enregistree.getCategorie(),
                enregistree.getCode(),
                enregistree.getDateDebut(),
                enregistree.getDateFin(),
                enregistree.getStatut(),
                enregistree.getDateRealisation()
        );
    }

    /**
     * Vérifie le rôle et l'accès au CSPS du dossier.
     */
    private void verifierAccesCsps(
            AuthenticatedUser principal,
            DossierSuivi dossier) {

        if (principal == null || principal.role() != Role.AGENT_SANTE) {
            throw new ForbiddenAccessException(
                    "Seul un agent de santé peut gérer le calendrier CPN."
            );
        }

        if (dossier.getPatiente() == null
                || dossier.getPatiente().getCsps() == null) {

            throw new BusinessException(
                    "La patiente de ce dossier n'est associée à aucun CSPS."
            );
        }

        if (!principal.canAccessCsps(
                dossier.getPatiente().getCsps().getId())) {

            throw new ForbiddenAccessException(
                    "Vous ne pouvez pas gérer le calendrier d'une patiente d'un autre CSPS."
            );
        }
    }

    /**
     * Construit une échéance CPN à partir d'une règle.
     */
    private EcheanceSuivi creerEcheance(
            DossierSuivi dossier,
            RegleCpn regle) {

        LocalDate dateDebut = dossier.getDateDernieresRegles()
                .plusWeeks(regle.semaineDebut());

        LocalDate dateFin = dossier.getDateDernieresRegles()
                .plusWeeks(regle.semaineFin());

        return EcheanceSuivi.builder()
                .dossier(dossier)
                .categorie(CategorieEcheance.CPN)
                .code(regle.code())
                .dateDebut(dateDebut)
                .dateFin(dateFin)
                .statut(StatutEcheance.A_VENIR)
                .build();
    }

    private record RegleCpn(
            String code,
            int semaineDebut,
            int semaineFin) {
    }
}
