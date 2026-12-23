
package safemama.suivi.service;

import java.time.LocalDate;
import java.util.List;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import safemama.Entity.Consultation;
import safemama.Entity.DossierSuivi;
import safemama.Entity.Nourrisson;
import safemama.Entity.Patiente;
import safemama.Entity.TypeDateReference;
import safemama.Repository.ConsultationRepository;
import safemama.Repository.DossierSuiviRepository;
import safemama.Repository.NourrissonRepository;
import safemama.Repository.PatienteRepository;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ForbiddenAccessException;
import safemama.common.exception.ResourceNotFoundException;
import safemama.patiente.dto.NourrissonResponse;
import safemama.security.config.AuthenticatedUser;
import safemama.security.entity.Role;
import safemama.security.entity.Utilisateur;
import safemama.suivi.dto.ConsultationResponse;
import safemama.suivi.dto.CreateDossierSuiviRequest;
import safemama.suivi.dto.DossierSuiviResponse;
import safemama.suivi.dto.EcheanceSuiviResponse;
import safemama.suivi.dto.NourrissonRapportResponse;
import safemama.suivi.dto.RapportDossierSuiviResponse;
import safemama.suivi.dto.UpdateDossierSuiviRequest;
import safemama.suivi.dto.VaccinationResponse;
import safemama.suivi.entity.CategorieEcheance;
import safemama.suivi.entity.EcheanceSuivi;
import safemama.suivi.entity.StatutEcheance;
import safemama.suivi.entity.Vaccination;
import safemama.suivi.repository.EcheanceSuiviRepository;
import safemama.suivi.repository.VaccinationRepository;

@Service
@RequiredArgsConstructor
public class DossierSuiviService {

    private final DossierSuiviRepository dossierSuiviRepository;
    private final PatienteRepository patienteRepository;
    private final ConsultationRepository consultationRepository;
    private final EcheanceSuiviRepository echeanceSuiviRepository;
    private final VaccinationRepository vaccinationRepository;
    private final CalendrierCpnService calendrierCpnService;
    private final NourrissonRepository nourrissonRepository;

    @Transactional
    public DossierSuiviResponse creerDossier(
            Long patienteId,
            CreateDossierSuiviRequest request,
            AuthenticatedUser principal) {

        Patiente patiente = patienteRepository.findById(patienteId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Patiente introuvable"
                ));

        verifierAgentEtAcces(principal, patiente);

        if (dossierSuiviRepository.existsByPatienteId(patienteId)) {
            throw new BusinessException(
                    "Cette patiente possède déjà un dossier de suivi"
            );
        }

        validerDateReference(
                request.typeDateReference(),
                request.dateReference()
        );

        LocalDate dateDernieresRegles = null;
        LocalDate datePrevueAccouchement = null;

        if (request.typeDateReference()
                == TypeDateReference.DERNIERES_REGLES) {

            dateDernieresRegles = request.dateReference();

        } else if (request.typeDateReference()
                == TypeDateReference.DATE_PREVUE_ACCOUCHEMENT) {

            datePrevueAccouchement = request.dateReference();
            dateDernieresRegles = request.dateReference().minusDays(280);
        }

        DossierSuivi dossier = DossierSuivi.builder()
                .patiente(patiente)
                .dateCreation(LocalDate.now())
                .typeDateReference(request.typeDateReference())
                .dateReference(request.dateReference())
                .dateDernieresRegles(dateDernieresRegles)
                .datePrevueAccouchement(datePrevueAccouchement)
                .build();

        DossierSuivi dossierEnregistre =
                dossierSuiviRepository.save(dossier);

        // Génération automatique des quatre CPN
        // lorsque les dernières règles sont connues.
        if (dossierEnregistre.getDateDernieresRegles() != null) {
            calendrierCpnService.genererCalendrier(dossierEnregistre);
        }

        return convertirEnResponse(dossierEnregistre);
    }

    @Transactional
    public DossierSuiviResponse modifierDateReference(
            Long patienteId,
            UpdateDossierSuiviRequest request,
            AuthenticatedUser principal) {

        Patiente patiente = patienteRepository.findById(patienteId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Patiente introuvable"
                ));

        verifierAgentEtAcces(principal, patiente);

        DossierSuivi dossier = dossierSuiviRepository
                .findByPatienteId(patienteId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Aucun dossier de suivi trouvé pour cette patiente"
                ));

        validerDateReference(
                request.typeDateReference(),
                request.dateReference()
        );

        dossier.setTypeDateReference(request.typeDateReference());
        dossier.setDateReference(request.dateReference());

        switch (request.typeDateReference()) {

            case DERNIERES_REGLES -> {
                dossier.setDateDernieresRegles(request.dateReference());
                dossier.setDatePrevueAccouchement(
                        request.dateReference().plusDays(280)
                );
            }

            case DATE_PREVUE_ACCOUCHEMENT -> {
                dossier.setDatePrevueAccouchement(request.dateReference());
                dossier.setDateDernieresRegles(
                        request.dateReference().minusDays(280)
                );
            }

            case NAISSANCE_BEBE -> {
                dossier.setDateDernieresRegles(null);
                dossier.setDatePrevueAccouchement(null);
            }
        }

        DossierSuivi dossierEnregistre =
                dossierSuiviRepository.save(dossier);

        if (request.typeDateReference()
                == TypeDateReference.NAISSANCE_BEBE) {

            // Les CPN futures ne sont plus applicables après la naissance.
            List<EcheanceSuivi> echeances =
                    echeanceSuiviRepository
                            .findByDossierIdOrderByDateDebutAsc(
                                    dossier.getId()
                            );

            for (EcheanceSuivi echeance : echeances) {

                if (echeance.getCategorie() == CategorieEcheance.CPN
                        && echeance.getStatut() != StatutEcheance.REALISEE
                        && echeance.getStatut() != StatutEcheance.ANNULEE) {

                    echeance.setStatut(StatutEcheance.ANNULEE);
                    echeanceSuiviRepository.save(echeance);
                }
            }

        } else {
            calendrierCpnService.recalculerCalendrier(dossierEnregistre);
        }

        return convertirEnResponse(dossierEnregistre);
    }

    @Transactional(readOnly = true)
    public DossierSuiviResponse consulterDossier(
            Long patienteId,
            AuthenticatedUser principal) {

        Patiente patiente = patienteRepository.findById(patienteId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Patiente introuvable"
                ));

        verifierAgentEtAcces(principal, patiente);

        DossierSuivi dossier = dossierSuiviRepository
                .findByPatienteId(patienteId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Aucun dossier de suivi trouvé pour cette patiente"
                ));

        return convertirEnResponse(dossier);
    }

    @Transactional(readOnly = true)
    public RapportDossierSuiviResponse genererRapport(
            Long patienteId,
            AuthenticatedUser principal) {

        DossierSuivi dossier = dossierSuiviRepository
                .findByPatienteId(patienteId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Aucun dossier de suivi trouvé pour cette patiente"
                ));

        verifierAgentEtAcces(principal, dossier.getPatiente());

        List<ConsultationResponse> consultations =
                consultationRepository
                        .findByDossierIdOrderByDateConsultationDesc(
                                dossier.getId()
                        )
                        .stream()
                        .map(this::convertirConsultation)
                        .toList();

        List<EcheanceSuiviResponse> echeances =
                echeanceSuiviRepository
                        .findByDossierIdOrderByDateDebutAsc(dossier.getId())
                        .stream()
                        .filter(e -> e.getCategorie() == CategorieEcheance.CPN
                                || e.getCategorie() == CategorieEcheance.VAT)
                        .map(this::convertirEcheance)
                        .toList();

        List<VaccinationResponse> vaccinations =
                vaccinationRepository
                        .findByEcheanceDossierIdOrderByDateAdministrationDesc(
                                dossier.getId()
                        )
                        .stream()
                        .filter(v -> v.getEcheance().getCategorie()
                                == CategorieEcheance.VAT)
                        .map(this::convertirVaccination)
                        .toList();

        List<NourrissonRapportResponse> nourrissons =
                nourrissonRepository.findByMereId(patienteId)
                        .stream()
                        .map(nourrisson -> {

                            List<EcheanceSuiviResponse> calendrierPev =
                                    echeanceSuiviRepository
                                            .findByNourrissonIdOrderByDateDebutAsc(
                                                    nourrisson.getId()
                                            )
                                            .stream()
                                            .map(this::convertirEcheance)
                                            .toList();

                            List<VaccinationResponse> vaccinationsPev =
                                    vaccinationRepository
                                            .findByEcheanceNourrissonIdOrderByDateAdministrationDesc(
                                                    nourrisson.getId()
                                            )
                                            .stream()
                                            .map(this::convertirVaccination)
                                            .toList();

                            NourrissonResponse nourrissonResponse =
                                    new NourrissonResponse(
                                            nourrisson.getId(),
                                            nourrisson.getMere().getId(),
                                            nourrisson.getNom(),
                                            nourrisson.getSexe(),
                                            nourrisson.getPoids(),
                                            nourrisson.getDateNaissance(),
                                            nourrisson.getCreatedAt()
                                    );

                            return new NourrissonRapportResponse(
                                    nourrissonResponse,
                                    calendrierPev,
                                    vaccinationsPev
                            );
                        })
                        .toList();

        return new RapportDossierSuiviResponse(
                convertirEnResponse(dossier),
                consultations,
                echeances,
                vaccinations,
                nourrissons
        );
    }

    private void verifierAgentEtAcces(
            AuthenticatedUser principal,
            Patiente patiente) {

        if (principal == null || principal.role() != Role.AGENT_SANTE) {
            throw new ForbiddenAccessException(
                    "Seul un agent de santé peut effectuer cette opération."
            );
        }

        if (patiente == null || patiente.getCsps() == null) {
            throw new BusinessException(
                    "La patiente n'est associée à aucun CSPS."
            );
        }

        if (!principal.canAccessCsps(patiente.getCsps().getId())) {
            throw new ForbiddenAccessException(
                    "Vous ne pouvez pas accéder aux données d'une patiente d'un autre CSPS."
            );
        }
    }

    private ConsultationResponse convertirConsultation(
            Consultation consultation) {

        Utilisateur professionnel = consultation.getProfessionnel();

        return new ConsultationResponse(
                consultation.getId(),
                consultation.getDossier().getId(),
                consultation.getDateConsultation(),
                consultation.getTypeConsultation(),
                consultation.getObservations(),
                professionnel.getId(),
                consultation.getCreatedAt()
        );
    }

    private EcheanceSuiviResponse convertirEcheance(
            EcheanceSuivi echeance) {

        return new EcheanceSuiviResponse(
                echeance.getId(),
                echeance.getDossier() != null
                        ? echeance.getDossier().getId() : null,
                echeance.getNourrisson() != null
                        ? echeance.getNourrisson().getId() : null,
                echeance.getCategorie(),
                echeance.getCode(),
                echeance.getDateDebut(),
                echeance.getDateFin(),
                echeance.getStatut(),
                echeance.getDateRealisation()
        );
    }

    private VaccinationResponse convertirVaccination(
            Vaccination vaccination) {

        Utilisateur professionnel = vaccination.getProfessionnel();

        return new VaccinationResponse(
                vaccination.getId(),
                vaccination.getEcheance().getId(),
                vaccination.getEcheance().getCode(),
                vaccination.getEcheance().getCategorie(),
                vaccination.getDateAdministration(),
                vaccination.getNumeroLot(),
                professionnel.getId(),
                professionnel.getNom(),
                professionnel.getPrenom(),
                vaccination.getObservations(),
                vaccination.getCreatedAt()
        );
    }

    private void validerDateReference(
            TypeDateReference type,
            LocalDate date) {

        if (type == null || date == null) {
            throw new BusinessException(
                    "Le type et la date de référence sont obligatoires"
            );
        }

        if ((type == TypeDateReference.DERNIERES_REGLES
                || type == TypeDateReference.NAISSANCE_BEBE)
                && date.isAfter(LocalDate.now())) {

            throw new BusinessException(
                    "Cette date de référence ne peut pas être dans le futur"
            );
        }
    }

    private DossierSuiviResponse convertirEnResponse(
            DossierSuivi dossier) {

        return new DossierSuiviResponse(
                dossier.getId(),
                dossier.getPatiente().getId(),
                dossier.getDateCreation(),
                dossier.getTypeDateReference(),
                dossier.getDateReference(),
                dossier.getDateDernieresRegles(),
                dossier.getDatePrevueAccouchement(),
                dossier.getCreatedAt(),
                dossier.getUpdatedAt()
        );
    }
}
