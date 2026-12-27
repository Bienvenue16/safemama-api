
package safemama.suivi.service;

import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import safemama.Entity.Consultation;
import safemama.Entity.DossierSuivi;
import safemama.Entity.TypeConsultation;
import safemama.Repository.ConsultationRepository;
import safemama.Repository.DossierSuiviRepository;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ForbiddenAccessException;
import safemama.common.exception.ResourceNotFoundException;
import safemama.security.config.AuthenticatedUser;
import safemama.security.entity.Role;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.UtilisateurRepository;
import safemama.suivi.dto.ConsultationResponse;
import safemama.suivi.dto.EnregistrerConsultationRequest;
import safemama.suivi.entity.CategorieEcheance;
import safemama.suivi.entity.EcheanceSuivi;
import safemama.suivi.entity.StatutEcheance;
import safemama.suivi.repository.EcheanceSuiviRepository;

@Service
@RequiredArgsConstructor
public class ConsultationService {

    private final ConsultationRepository consultationRepository;
    private final DossierSuiviRepository dossierSuiviRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final EcheanceSuiviRepository echeanceSuiviRepository;

    @Transactional
    public ConsultationResponse enregistrer(
            Long dossierId,
            EnregistrerConsultationRequest request,
            AuthenticatedUser principal) {

        verifierAgentEtAcces(principal, dossierId);

        DossierSuivi dossier = dossierSuiviRepository.findById(dossierId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Dossier de suivi introuvable."
                ));

        Utilisateur agent = utilisateurRepository
                .findWithCspsById(principal.id())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Agent de santé introuvable."
                ));

        boolean premiereCpn =
                request.typeConsultation() == TypeConsultation.CPN
                && !consultationRepository.existsByDossierIdAndTypeConsultation(
                        dossierId,
                        TypeConsultation.CPN
                );

        EcheanceSuivi echeance = null;

        if (request.typeConsultation() == TypeConsultation.CPN) {

            if (request.echeanceId() == null) {
                throw new BusinessException(
                        "Une échéance CPN doit être sélectionnée."
                );
            }

            echeance = echeanceSuiviRepository.findById(request.echeanceId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Échéance CPN introuvable."
                    ));

            if (echeance.getCategorie() != CategorieEcheance.CPN
                    || echeance.getDossier() == null
                    || !echeance.getDossier().getId().equals(dossierId)) {
                throw new BusinessException(
                        "L'échéance sélectionnée n'appartient pas à ce dossier CPN."
                );
            }

            if (echeance.getStatut() == StatutEcheance.REALISEE
                    || echeance.getStatut() == StatutEcheance.ANNULEE) {
                throw new BusinessException(
                        "Cette échéance CPN est déjà réalisée ou annulée."
                );
            }

            if (request.dateConsultation().isBefore(echeance.getDateDebut())
        || request.dateConsultation().isAfter(echeance.getDateFin())) {

    throw new BusinessException(
            "La date de consultation doit être comprise entre "
                    + echeance.getDateDebut()
                    + " et "
                    + echeance.getDateFin()
                    + " pour l'échéance "
                    + echeance.getCode()
                    + "."
    );
}

            if (consultationRepository.existsByEcheanceId(echeance.getId())) {
                throw new BusinessException(
                        "Une consultation est déjà rattachée à cette échéance."
                );
            }

        } else if (request.echeanceId() != null) {
            throw new BusinessException(
                    "Seule une consultation CPN peut être rattachée à une échéance CPN."
            );
        }

        Consultation consultation = Consultation.builder()
                .dossier(dossier)
                .echeance(echeance)
                .dateConsultation(request.dateConsultation())
                .typeConsultation(request.typeConsultation())
                .observations(request.observations())
                .professionnel(agent)
                .build();

        Consultation enregistree = consultationRepository.save(consultation);

        if (echeance != null) {
            echeance.setStatut(StatutEcheance.REALISEE);
            echeance.setDateRealisation(request.dateConsultation());
            echeanceSuiviRepository.save(echeance);
        }

        if (premiereCpn) {
            boolean vat1Existe = echeanceSuiviRepository
                    .findByDossierIdAndCode(dossierId, "VAT1")
                    .isPresent();

            if (!vat1Existe) {
                EcheanceSuivi vat1 = EcheanceSuivi.builder()
                        .dossier(dossier)
                        .categorie(CategorieEcheance.VAT)
                        .code("VAT1")
                        .dateDebut(request.dateConsultation())
                        .dateFin(request.dateConsultation())
                        .statut(StatutEcheance.A_VENIR)
                        .build();

                echeanceSuiviRepository.save(vat1);
            }
        }

        return convertirEnResponse(enregistree);
    }

    @Transactional(readOnly = true)
    public List<ConsultationResponse> consulterHistorique(
            Long dossierId,
            AuthenticatedUser principal) {

        verifierAgentEtAcces(principal, dossierId);

        return consultationRepository
                .findByDossierIdOrderByDateConsultationDesc(dossierId)
                .stream()
                .map(this::convertirEnResponse)
                .toList();
    }

    private void verifierAgentEtAcces(
            AuthenticatedUser principal,
            Long dossierId) {

        if (principal == null || principal.role() != Role.AGENT_SANTE) {
            throw new ForbiddenAccessException(
                    "Seul un agent de santé peut accéder à ces informations."
            );
        }

        DossierSuivi dossier = dossierSuiviRepository.findById(dossierId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Dossier de suivi introuvable."
                ));

        if (dossier.getPatiente().getCsps() == null
                || principal.cspsId() == null
                || !principal.cspsId().equals(
                        dossier.getPatiente().getCsps().getId())) {
            throw new ForbiddenAccessException(
                    "Vous ne pouvez pas accéder au dossier d'une patiente d'un autre CSPS."
            );
        }
    }

    private ConsultationResponse convertirEnResponse(
            Consultation consultation) {

        return new ConsultationResponse(
                consultation.getId(),
                consultation.getDossier().getId(),
                consultation.getDateConsultation(),
                consultation.getTypeConsultation(),
                consultation.getObservations(),
                consultation.getProfessionnel().getId(),
                consultation.getCreatedAt()
        );
    }
}
