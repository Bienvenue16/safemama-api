
package safemama.suivi.export;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import safemama.Entity.Patiente;
import safemama.suivi.dto.ConsultationResponse;
import safemama.suivi.dto.RapportDossierSuiviResponse;

class PdfDossierSuiviGeneratorTest {

    private PdfDossierSuiviGenerator generator;

    @BeforeEach
    void preparer() {
        generator = new PdfDossierSuiviGenerator();
    }

    @Test
    void genererPdfAvecRapportEtPatienteAbsents() throws IOException {
        byte[] resultat = generator.generer(null, null);

        assertNotNull(resultat);
        assertTrue(resultat.length > 0);

        try (PDDocument document = Loader.loadPDF(resultat)) {
            assertTrue(document.getNumberOfPages() >= 1);

            String contenu = new PDFTextStripper().getText(document);

            assertTrue(contenu.contains("DOSSIER DE SUIVI MATERNEL ET INFANTILE"));
            assertTrue(contenu.contains("Informations de la patiente indisponibles."));
            assertTrue(contenu.contains("Aucun dossier de suivi disponible."));
            assertTrue(contenu.contains("Aucune consultation enregistree."));
            assertTrue(contenu.contains("Aucune echeance CPN ou VAT enregistree."));
            assertTrue(contenu.contains("Aucune vaccination VAT enregistree."));
            assertTrue(contenu.contains("Aucun nourrisson enregistre."));
        }
    }

    @Test
    void genererPdfAvecRapportVide() throws IOException {
        Patiente patiente = mock(Patiente.class);
        RapportDossierSuiviResponse rapport =
                mock(RapportDossierSuiviResponse.class);

        when(patiente.getNom()).thenReturn("TEST PATIENTE");
        when(patiente.getPrenom()).thenReturn("AWA");
        when(patiente.getNumeroTelephone()).thenReturn("70000000");

        when(rapport.consultations()).thenReturn(null);
        when(rapport.echeances()).thenReturn(null);
        when(rapport.vaccinations()).thenReturn(null);
        when(rapport.nourrissons()).thenReturn(null);

        byte[] resultat = generator.generer(patiente, rapport);

        assertNotNull(resultat);
        assertTrue(resultat.length > 0);

        try (PDDocument document = Loader.loadPDF(resultat)) {
            String contenu = new PDFTextStripper().getText(document);

            assertTrue(contenu.contains("TEST PATIENTE"));
            assertTrue(contenu.contains("AWA"));
            assertTrue(contenu.contains("70000000"));
            assertTrue(contenu.contains("Aucune consultation enregistree."));
            assertTrue(contenu.contains("Aucune vaccination VAT enregistree."));
        }
    }

    @Test
    void genererPdfAvecConsultationsEtIgnorerLesElementsNuls()
            throws IOException {

        Patiente patiente = mock(Patiente.class);
        RapportDossierSuiviResponse rapport =
                mock(RapportDossierSuiviResponse.class);

        ConsultationResponse consultation =
                mock(ConsultationResponse.class);

        when(patiente.getNom()).thenReturn("OUEDRAOGO");
        when(patiente.getPrenom()).thenReturn("AMINATA");

        when(consultation.observations())
                .thenReturn("ObservationCliniqueUnique");

        when(rapport.consultations())
                .thenReturn(Arrays.asList(null, consultation));

        byte[] resultat = generator.generer(patiente, rapport);

        assertNotNull(resultat);
        assertTrue(resultat.length > 0);

        try (PDDocument document = Loader.loadPDF(resultat)) {
            String contenu = new PDFTextStripper().getText(document);

            assertTrue(contenu.contains("OUEDRAOGO"));
            assertTrue(contenu.contains("AMINATA"));
            assertTrue(contenu.contains("ObservationCliniqueUnique"));
            assertTrue(contenu.contains("3. CONSULTATIONS"));
            assertFalse(contenu.contains("null"));
        }
    }

    @Test
    void genererPdfAvecBeaucoupDeConsultationsEtCreerPlusieursPages()
            throws IOException {

        Patiente patiente = mock(Patiente.class);
        RapportDossierSuiviResponse rapport =
                mock(RapportDossierSuiviResponse.class);

        ConsultationResponse consultation =
                mock(ConsultationResponse.class);

        when(consultation.observations()).thenReturn(
                "ObservationCliniqueUnique ".repeat(35)
        );

        List<ConsultationResponse> consultations =
                Collections.nCopies(120, consultation);

        when(rapport.consultations()).thenReturn(consultations);

        byte[] resultat = generator.generer(patiente, rapport);

        assertNotNull(resultat);
        assertTrue(resultat.length > 0);

        try (PDDocument document = Loader.loadPDF(resultat)) {
            assertTrue(
                    document.getNumberOfPages() > 1,
                    "Le PDF doit créer plusieurs pages pour un dossier volumineux."
            );

            String contenu = new PDFTextStripper().getText(document);

            assertTrue(contenu.contains("ObservationCliniqueUnique"));
            assertTrue(contenu.contains("6. NOURRISSONS ET SUIVI PEV"));
        }
    }
}
