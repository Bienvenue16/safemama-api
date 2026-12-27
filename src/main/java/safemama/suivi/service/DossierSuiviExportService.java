package safemama.suivi.service;

import java.io.IOException;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import safemama.Entity.Patiente;
import safemama.Repository.PatienteRepository;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ForbiddenAccessException;
import safemama.common.exception.ResourceNotFoundException;
import safemama.security.config.AuthenticatedUser;
import safemama.security.entity.Role;
import safemama.suivi.dto.RapportDossierSuiviResponse;
import safemama.suivi.export.ExcelDossierSuiviGenerator;
import safemama.suivi.export.PdfDossierSuiviGenerator;

@Service
@RequiredArgsConstructor
public class DossierSuiviExportService {

    private final DossierSuiviService dossierSuiviService;
    private final PatienteRepository patienteRepository;
    private final PdfDossierSuiviGenerator pdfGenerator;
    private final ExcelDossierSuiviGenerator excelGenerator;

    @Transactional(readOnly = true)
    public byte[] exporterPdf(
            Long patienteId,
            AuthenticatedUser principal) {

        RapportDossierSuiviResponse rapport =
                dossierSuiviService.genererRapport(patienteId, principal);

        Patiente patiente = recupererPatiente(patienteId, principal);

        try {
            return pdfGenerator.generer(patiente, rapport);
        } catch (IOException e) {
            throw new BusinessException(
                    "Une erreur est survenue lors de la generation du PDF."
            );
        }
    }

    @Transactional(readOnly = true)
    public byte[] exporterExcel(
            Long patienteId,
            AuthenticatedUser principal) {

        RapportDossierSuiviResponse rapport =
                dossierSuiviService.genererRapport(patienteId, principal);

        Patiente patiente = recupererPatiente(patienteId, principal);

        try {
            return excelGenerator.generer(patiente, rapport);
        } catch (IOException e) {
            throw new BusinessException(
                    "Une erreur est survenue lors de la generation du fichier Excel."
            );
        }
    }

    private Patiente recupererPatiente(
            Long patienteId,
            AuthenticatedUser principal) {

        if (principal == null || principal.role() != Role.AGENT_SANTE) {
            throw new ForbiddenAccessException(
                    "Seul un agent de sante peut exporter un dossier de suivi."
            );
        }

        Patiente patiente = patienteRepository.findById(patienteId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Patiente introuvable"));

        if (patiente.getCsps() == null
                || patiente.getCsps().getId() == null) {
            throw new BusinessException(
                    "La patiente n'est associee a aucun CSPS."
            );
        }

        if (!principal.canAccessCsps(patiente.getCsps().getId())) {
            throw new ForbiddenAccessException(
                    "Vous ne pouvez pas exporter les donnees d'une patiente d'un autre CSPS."
            );
        }

        return patiente;
    }
}