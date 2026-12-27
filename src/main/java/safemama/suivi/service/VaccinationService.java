
package safemama.suivi.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import safemama.Entity.DossierSuivi;
import safemama.Entity.Nourrisson;
import safemama.Repository.DossierSuiviRepository;
import safemama.Repository.NourrissonRepository;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ForbiddenAccessException;
import safemama.common.exception.ResourceNotFoundException;
import safemama.security.config.AuthenticatedUser;
import safemama.security.entity.Role;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.UtilisateurRepository;
import safemama.suivi.dto.EnregistrerVaccinationRequest;
import safemama.suivi.dto.VaccinationResponse;
import safemama.suivi.entity.CategorieEcheance;
import safemama.suivi.entity.EcheanceSuivi;
import safemama.suivi.entity.StatutEcheance;
import safemama.suivi.entity.Vaccination;
import safemama.suivi.repository.EcheanceSuiviRepository;
import safemama.suivi.repository.VaccinationRepository;

@Service
@RequiredArgsConstructor
public class VaccinationService {

    private final VaccinationRepository vaccinationRepository;
    private final EcheanceSuiviRepository echeanceSuiviRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final DossierSuiviRepository dossierSuiviRepository;
    private final NourrissonRepository nourrissonRepository;

    @Transactional
    public VaccinationResponse enregistrer(
            Long echeanceId,
            EnregistrerVaccinationRequest request) {

        AuthenticatedUser principal = recupererAgentConnecte();

        if (request.dateAdministration().isAfter(LocalDate.now())) {
            throw new BusinessException(
                    "La date d'administration ne peut pas être dans le futur."
            );
        }

        EcheanceSuivi echeance = echeanceSuiviRepository.findById(echeanceId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Échéance de suivi introuvable."
                ));

        verifierAccesCsps(principal, echeance);

        if (echeance.getCategorie() == CategorieEcheance.CPN) {
            throw new BusinessException(
                    "Une consultation CPN ne peut pas être enregistrée comme vaccination."
            );
        }

        if (echeance.getStatut() == StatutEcheance.ANNULEE) {
            throw new BusinessException(
                    "Impossible de vacciner sur une échéance annulée."
            );
        }

        if (vaccinationRepository.findByEcheanceId(echeanceId).isPresent()) {
            throw new BusinessException(
                    "Une vaccination existe déjà pour cette échéance."
            );
        }

        verifierOrdreEtDelaiVat(
                echeance,
                request.dateAdministration()
        );

        Utilisateur agent = utilisateurRepository
                .findWithCspsById(principal.id())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Agent de santé introuvable."
                ));

        Vaccination vaccination = Vaccination.builder()
                .echeance(echeance)
                .dateAdministration(request.dateAdministration())
                .numeroLot(request.numeroLot())
                .professionnel(agent)
                .observations(request.observations())
                .build();

        echeance.setStatut(StatutEcheance.REALISEE);
        echeance.setDateRealisation(request.dateAdministration());

        Vaccination enregistree = vaccinationRepository.save(vaccination);
        echeanceSuiviRepository.save(echeance);

        if (echeance.getCategorie() == CategorieEcheance.VAT) {
            recalculerProchaineVat(echeance);
        }

        return convertirEnResponse(enregistree);
    }

    @Transactional(readOnly = true)
    public List<VaccinationResponse> consulterHistoriqueDossier(
            Long dossierId) {

        AuthenticatedUser principal = recupererAgentConnecte();

        DossierSuivi dossier = dossierSuiviRepository.findById(dossierId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Dossier de suivi introuvable."
                ));

        if (dossier.getPatiente() == null
                || dossier.getPatiente().getCsps() == null) {
            throw new BusinessException(
                    "Le dossier n'est associé à aucun CSPS."
            );
        }

        if (!principal.canAccessCsps(
                dossier.getPatiente().getCsps().getId())) {
            throw new ForbiddenAccessException(
                    "Vous ne pouvez pas consulter le dossier d'une patiente d'un autre CSPS."
            );
        }

        return vaccinationRepository
                .findByEcheanceDossierIdOrderByDateAdministrationDesc(dossierId)
                .stream()
                .filter(v -> v.getEcheance().getCategorie() == CategorieEcheance.VAT)
                .map(this::convertirEnResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<VaccinationResponse> consulterHistoriqueNourrisson(
            Long nourrissonId) {

        AuthenticatedUser principal = recupererAgentConnecte();

        Nourrisson nourrisson = nourrissonRepository.findById(nourrissonId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Nourrisson introuvable."
                ));

        if (nourrisson.getMere() == null
                || nourrisson.getMere().getCsps() == null) {
            throw new BusinessException(
                    "Le nourrisson n'est associé à aucun CSPS."
            );
        }

        if (!principal.canAccessCsps(
                nourrisson.getMere().getCsps().getId())) {
            throw new ForbiddenAccessException(
                    "Vous ne pouvez pas consulter le dossier d'un nourrisson suivi par un autre CSPS."
            );
        }

        return vaccinationRepository
                .findByEcheanceNourrissonIdOrderByDateAdministrationDesc(nourrissonId)
                .stream()
                .filter(v -> v.getEcheance().getCategorie() == CategorieEcheance.PEV)
                .map(this::convertirEnResponse)
                .toList();
    }

    private VaccinationResponse convertirEnResponse(Vaccination vaccination) {

        EcheanceSuivi echeance = vaccination.getEcheance();
        Utilisateur professionnel = vaccination.getProfessionnel();

        return new VaccinationResponse(
                vaccination.getId(),
                echeance.getId(),
                echeance.getCode(),
                echeance.getCategorie(),
                vaccination.getDateAdministration(),
                vaccination.getNumeroLot(),
                professionnel.getId(),
                professionnel.getNom(),
                professionnel.getPrenom(),
                vaccination.getObservations(),
                vaccination.getCreatedAt()
        );
    }

    private AuthenticatedUser recupererAgentConnecte() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !(authentication.getPrincipal()
                instanceof AuthenticatedUser principal)) {
            throw new ForbiddenAccessException(
                    "Utilisateur authentifié introuvable."
            );
        }

        if (principal.role() != Role.AGENT_SANTE) {
            throw new ForbiddenAccessException(
                    "Seul un agent de santé peut effectuer cette opération."
            );
        }

        return principal;
    }

    private void verifierAccesCsps(
            AuthenticatedUser principal,
            EcheanceSuivi echeance) {

        Long cspsId;

        if (echeance.getDossier() != null) {
            if (echeance.getDossier().getPatiente() == null
                    || echeance.getDossier().getPatiente().getCsps() == null) {
                throw new BusinessException(
                        "Le dossier n'est associé à aucun CSPS."
                );
            }

            cspsId = echeance.getDossier()
                    .getPatiente()
                    .getCsps()
                    .getId();

        } else if (echeance.getNourrisson() != null) {
            if (echeance.getNourrisson().getMere() == null
                    || echeance.getNourrisson().getMere().getCsps() == null) {
                throw new BusinessException(
                        "Le nourrisson n'est associé à aucun CSPS."
                );
            }

            cspsId = echeance.getNourrisson()
                    .getMere()
                    .getCsps()
                    .getId();

        } else {
            throw new BusinessException(
                    "Cette échéance n'est associée à aucun dossier ni nourrisson."
            );
        }

        if (!principal.canAccessCsps(cspsId)) {
            throw new ForbiddenAccessException(
                    "Vous ne pouvez pas intervenir sur une patiente d'un autre CSPS."
            );
        }
    }

    private void verifierOrdreEtDelaiVat(
            EcheanceSuivi echeance,
            LocalDate dateAdministration) {

        if (echeance.getCategorie() != CategorieEcheance.VAT) {
            return;
        }

        String code = echeance.getCode();

        if (code == null || !code.matches("VAT[1-5]")) {
            throw new BusinessException("Code VAT invalide.");
        }

        int numeroDose = Integer.parseInt(code.substring(3));

        if (numeroDose == 1) {
            return;
        }

        if (echeance.getDossier() == null) {
            throw new BusinessException(
                    "L'échéance VAT doit être associée à un dossier."
            );
        }

        String codePrecedent = "VAT" + (numeroDose - 1);

        EcheanceSuivi precedente = echeanceSuiviRepository
                .findByDossierIdAndCode(
                        echeance.getDossier().getId(),
                        codePrecedent
                )
                .orElseThrow(() -> new BusinessException(
                        "L'échéance précédente " + codePrecedent
                                + " est introuvable."
                ));

        if (precedente.getStatut() != StatutEcheance.REALISEE
                || precedente.getDateRealisation() == null
                || vaccinationRepository.findByEcheanceId(precedente.getId())
                        .isEmpty()) {

            throw new BusinessException(
                    "La dose " + codePrecedent
                            + " doit être administrée avant " + code + "."
            );
        }

        LocalDate dateMinimum = switch (numeroDose) {
            case 2 -> precedente.getDateRealisation().plusMonths(1);
            case 3 -> precedente.getDateRealisation().plusMonths(6);
            case 4, 5 -> precedente.getDateRealisation().plusYears(1);
            default -> throw new BusinessException("Dose VAT invalide.");
        };

        if (dateAdministration.isBefore(dateMinimum)) {
            throw new BusinessException(
                    "La dose " + code
                            + " ne peut pas être administrée avant le "
                            + dateMinimum + "."
            );
        }
    }

    private void recalculerProchaineVat(EcheanceSuivi echeanceRealisee) {

        String code = echeanceRealisee.getCode();

        if (code == null || !code.matches("VAT[1-5]")) {
            throw new BusinessException(
                    "Code d'échéance VAT invalide."
            );
        }

        int numeroDose = Integer.parseInt(code.substring(3));

        if (numeroDose == 5) {
            return;
        }

        LocalDate dateReelle = echeanceRealisee.getDateRealisation();

        LocalDate prochaineDate = switch (numeroDose) {
            case 1 -> dateReelle.plusMonths(1);
            case 2 -> dateReelle.plusMonths(6);
            case 3, 4 -> dateReelle.plusYears(1);
            default -> throw new BusinessException(
                    "Numéro de dose VAT invalide."
            );
        };

        DossierSuivi dossier = echeanceRealisee.getDossier();

        if (dossier == null) {
            throw new BusinessException(
                    "L'échéance VAT doit être associée à un dossier de suivi."
            );
        }

        String prochainCode = "VAT" + (numeroDose + 1);

        EcheanceSuivi prochaine = echeanceSuiviRepository
                .findByDossierIdAndCode(dossier.getId(), prochainCode)
                .orElseGet(() -> EcheanceSuivi.builder()
                        .dossier(dossier)
                        .categorie(CategorieEcheance.VAT)
                        .code(prochainCode)
                        .statut(StatutEcheance.A_VENIR)
                        .build());

        if (prochaine.getStatut() == StatutEcheance.REALISEE) {
            return;
        }

        prochaine.setDateDebut(prochaineDate);
        prochaine.setDateFin(prochaineDate);
        prochaine.setStatut(StatutEcheance.A_VENIR);

        echeanceSuiviRepository.save(prochaine);
    }
}
