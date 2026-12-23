package safemama.suivi.service;

import java.io.IOException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import safemama.Entity.Patiente;
import safemama.Repository.PatienteRepository;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ResourceNotFoundException;
import safemama.security.config.AuthenticatedUser;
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

        Patiente patiente = recupererPatiente(patienteId);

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

        Patiente patiente = recupererPatiente(patienteId);

        try {
            return excelGenerator.generer(patiente, rapport);
        } catch (IOException e) {
            throw new BusinessException(
                    "Une erreur est survenue lors de la generation du fichier Excel."
            );
        }
    }

    private Patiente recupererPatiente(Long patienteId) {
        return patienteRepository.findById(patienteId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Patiente introuvable"));
    }
}