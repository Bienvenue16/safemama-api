
package safemama.suivi.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import safemama.Entity.Patiente;
import safemama.Repository.PatienteRepository;
import safemama.admin.entity.Csps;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ForbiddenAccessException;
import safemama.common.exception.ResourceNotFoundException;
import safemama.security.config.AuthenticatedUser;
import safemama.security.entity.Role;
import safemama.suivi.dto.RapportDossierSuiviResponse;
import safemama.suivi.export.ExcelDossierSuiviGenerator;
import safemama.suivi.export.PdfDossierSuiviGenerator;

@ExtendWith(MockitoExtension.class)
class DossierSuiviExportServiceTest {

    private static final Long PATIENTE_ID = 1L;
    private static final Long CSPS_ID = 10L;

    @Mock
    private DossierSuiviService dossierSuiviService;

    @Mock
    private PatienteRepository patienteRepository;

    @Mock
    private PdfDossierSuiviGenerator pdfGenerator;

    @Mock
    private ExcelDossierSuiviGenerator excelGenerator;

    @Mock
    private AuthenticatedUser principal;

    @Mock
    private Patiente patiente;

    @Mock
    private Csps csps;

    @Mock
    private RapportDossierSuiviResponse rapport;

    @InjectMocks
    private DossierSuiviExportService exportService;

    private void preparerRapport() {
        when(dossierSuiviService.genererRapport(PATIENTE_ID, principal))
                .thenReturn(rapport);
    }

    private void preparerPatienteAccessible() {
        preparerRapport();

        when(principal.role()).thenReturn(Role.AGENT_SANTE);

        when(patienteRepository.findById(PATIENTE_ID))
                .thenReturn(Optional.of(patiente));

        when(patiente.getCsps()).thenReturn(csps);
        when(csps.getId()).thenReturn(CSPS_ID);
        when(principal.canAccessCsps(CSPS_ID)).thenReturn(true);
    }

    @Test
    void exporterPdfPourAgentDuBonCsps() throws IOException {
        preparerPatienteAccessible();

        byte[] attendu = {1, 2, 3};

        when(pdfGenerator.generer(patiente, rapport))
                .thenReturn(attendu);

        byte[] resultat = exportService.exporterPdf(PATIENTE_ID, principal);

        assertArrayEquals(attendu, resultat);
        verify(pdfGenerator).generer(patiente, rapport);
    }

    @Test
    void exporterExcelPourAgentDuBonCsps() throws IOException {
        preparerPatienteAccessible();

        byte[] attendu = {4, 5, 6};

        when(excelGenerator.generer(patiente, rapport))
                .thenReturn(attendu);

        byte[] resultat = exportService.exporterExcel(PATIENTE_ID, principal);

        assertArrayEquals(attendu, resultat);
        verify(excelGenerator).generer(patiente, rapport);
    }

    @Test
    void refuserExportPdfPourAdministrateur() {
        preparerRapport();
        when(principal.role()).thenReturn(Role.ADMIN);

        assertThrows(
                ForbiddenAccessException.class,
                () -> exportService.exporterPdf(PATIENTE_ID, principal)
        );

        verifyNoInteractions(pdfGenerator);
    }

    @Test
    void refuserExportExcelPourAdministrateur() {
        preparerRapport();
        when(principal.role()).thenReturn(Role.ADMIN);

        assertThrows(
                ForbiddenAccessException.class,
                () -> exportService.exporterExcel(PATIENTE_ID, principal)
        );

        verifyNoInteractions(excelGenerator);
    }

    @Test
    void refuserExportSansUtilisateurAuthentifie() {
        assertThrows(
                ForbiddenAccessException.class,
                () -> exportService.exporterPdf(PATIENTE_ID, null)
        );

        verifyNoInteractions(pdfGenerator);
    }

    @Test
    void refuserExportPatienteDUnAutreCsps() {
        preparerRapport();
        when(principal.role()).thenReturn(Role.AGENT_SANTE);

        when(patienteRepository.findById(PATIENTE_ID))
                .thenReturn(Optional.of(patiente));
        when(patiente.getCsps()).thenReturn(csps);
        when(csps.getId()).thenReturn(CSPS_ID);
        when(principal.canAccessCsps(CSPS_ID)).thenReturn(false);

        assertThrows(
                ForbiddenAccessException.class,
                () -> exportService.exporterPdf(PATIENTE_ID, principal)
        );

        verifyNoInteractions(pdfGenerator);
    }

    @Test
    void refuserExportSiPatienteIntrouvable() {
        preparerRapport();
        when(principal.role()).thenReturn(Role.AGENT_SANTE);

        when(patienteRepository.findById(PATIENTE_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> exportService.exporterPdf(PATIENTE_ID, principal)
        );

        verifyNoInteractions(pdfGenerator);
    }

    @Test
    void refuserExportSiPatienteSansCsps() {
        preparerRapport();
        when(principal.role()).thenReturn(Role.AGENT_SANTE);

        when(patienteRepository.findById(PATIENTE_ID))
                .thenReturn(Optional.of(patiente));
        when(patiente.getCsps()).thenReturn(null);

        assertThrows(
                BusinessException.class,
                () -> exportService.exporterPdf(PATIENTE_ID, principal)
        );

        verifyNoInteractions(pdfGenerator);
    }

    @Test
    void refuserExportSiCspsSansIdentifiant() {
        preparerRapport();
        when(principal.role()).thenReturn(Role.AGENT_SANTE);

        when(patienteRepository.findById(PATIENTE_ID))
                .thenReturn(Optional.of(patiente));
        when(patiente.getCsps()).thenReturn(csps);
        when(csps.getId()).thenReturn(null);

        assertThrows(
                BusinessException.class,
                () -> exportService.exporterPdf(PATIENTE_ID, principal)
        );

        verifyNoInteractions(pdfGenerator);
    }

    @Test
    void convertirErreurGenerationPdfEnBusinessException() throws IOException {
        preparerPatienteAccessible();

        when(pdfGenerator.generer(patiente, rapport))
                .thenThrow(new IOException("Erreur PDF"));

        assertThrows(
                BusinessException.class,
                () -> exportService.exporterPdf(PATIENTE_ID, principal)
        );
    }

    @Test
    void convertirErreurGenerationExcelEnBusinessException() throws IOException {
        preparerPatienteAccessible();

        when(excelGenerator.generer(patiente, rapport))
                .thenThrow(new IOException("Erreur Excel"));

        assertThrows(
                BusinessException.class,
                () -> exportService.exporterExcel(PATIENTE_ID, principal)
        );
    }
}
