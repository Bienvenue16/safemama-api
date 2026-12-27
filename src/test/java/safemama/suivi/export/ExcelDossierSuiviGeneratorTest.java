package safemama.suivi.export;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;

import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ExcelDossierSuiviGeneratorTest {

    private ExcelDossierSuiviGenerator generator;

    @BeforeEach
    void setUp() {
        generator = new ExcelDossierSuiviGenerator();
    }

    @Test
    void genereUnClasseurExcelValideAvecSeptFeuilles() throws IOException {
        byte[] resultat = generator.generer(null, null);

        assertNotNull(resultat);
        assertTrue(resultat.length > 0);

        try (Workbook workbook = WorkbookFactory.create(
                new ByteArrayInputStream(resultat))) {

            assertEquals(7, workbook.getNumberOfSheets());

            assertEquals("Identite et dossier", workbook.getSheetName(0));
            assertEquals("Consultations", workbook.getSheetName(1));
            assertEquals("Echeances CPN-VAT", workbook.getSheetName(2));
            assertEquals("Vaccinations VAT", workbook.getSheetName(3));
            assertEquals("Nourrissons", workbook.getSheetName(4));
            assertEquals("Calendrier PEV", workbook.getSheetName(5));
            assertEquals("Vaccinations PEV", workbook.getSheetName(6));
        }
    }

    @Test
    void genereUnClasseurLorsqueLesDonneesSontAbsentes()
            throws IOException {
        byte[] resultat = generator.generer(null, null);

        try (Workbook workbook = WorkbookFactory.create(
                new ByteArrayInputStream(resultat))) {

            var feuille = workbook.getSheet("Identite et dossier");

            assertNotNull(feuille);
            assertEquals("Information patiente",
                    feuille.getRow(1).getCell(0).getStringCellValue());
            assertEquals("Aucune donnee disponible",
                    feuille.getRow(1).getCell(1).getStringCellValue());
        }
    }

    @Test
    void initialiseLesFeuillesAvecUnMessageEnAbsenceDeDonnees()
            throws IOException {
        byte[] resultat = generator.generer(null, null);

        try (Workbook workbook = WorkbookFactory.create(
                new ByteArrayInputStream(resultat))) {

            for (int i = 1; i < workbook.getNumberOfSheets(); i++) {
                var feuille = workbook.getSheetAt(i);

                assertNotNull(feuille.getRow(0));
                assertNotNull(feuille.getRow(1));
                assertEquals("Aucune donnee disponible",
                        feuille.getRow(1).getCell(0).getStringCellValue(),
                        "Feuille : " + feuille.getSheetName());
            }
        }
    }

    @Test
    void configureLesVoletsFigesSurLesSeptFeuilles()
            throws IOException {
        byte[] resultat = generator.generer(null, null);

        try (Workbook workbook = WorkbookFactory.create(
                new ByteArrayInputStream(resultat))) {

            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                var feuille = workbook.getSheetAt(i);

                assertNotNull(feuille.getPaneInformation());
                assertEquals(1,
                        feuille.getPaneInformation()
                                .getHorizontalSplitPosition());
            }
        }
    }
}