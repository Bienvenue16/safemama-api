package safemama.suivi.export;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import safemama.Entity.Patiente;
import safemama.suivi.dto.*;

@Component
public class ExcelDossierSuiviGenerator {

    public byte[] generer(
            Patiente patiente,
            RapportDossierSuiviResponse rapport) throws IOException {

        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {

            CellStyle entete = workbook.createCellStyle();
            Font policeEntete = workbook.createFont();
            policeEntete.setBold(true);
            entete.setFont(policeEntete);
            entete.setFillForegroundColor(
                    IndexedColors.LIGHT_BLUE.getIndex());
            entete.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            creerFeuilleIdentite(workbook, entete, patiente, rapport);
            creerFeuilleConsultations(workbook, entete, rapport);
            creerFeuilleEcheances(workbook, entete, rapport);
            creerFeuilleVaccinationsVat(workbook, entete, rapport);
            creerFeuilleNourrissons(workbook, entete, rapport);
            creerFeuilleCalendrierPev(workbook, entete, rapport);
            creerFeuilleVaccinationsPev(workbook, entete, rapport);

            workbook.write(output);
            return output.toByteArray();
        }
    }

    private void creerFeuilleIdentite(
            Workbook wb, CellStyle style,
            Patiente p, RapportDossierSuiviResponse r) {

        List<String[]> lignes = new ArrayList<>();

        lignes.add(new String[]{"Nom", val(p.getNom())});
        lignes.add(new String[]{"Prenom", val(p.getPrenom())});
        lignes.add(new String[]{"Age", val(p.getAge())});
        lignes.add(new String[]{"Telephone", val(p.getNumeroTelephone())});
        lignes.add(new String[]{"Village", val(p.getVillage())});
        lignes.add(new String[]{"Adresse", val(p.getAdresse())});
        lignes.add(new String[]{"Statut maternite", val(p.getStatutMaternite())});
        lignes.add(new String[]{"CSPS ID",
                p.getCsps() == null ? "Non renseigne" : val(p.getCsps().getId())});

        DossierSuiviResponse d = r.dossier();

        lignes.add(new String[]{"Identifiant dossier", val(d.id())});
        lignes.add(new String[]{"Date creation", val(d.dateCreation())});
        lignes.add(new String[]{"Type date reference", val(d.typeDateReference())});
        lignes.add(new String[]{"Date reference", val(d.dateReference())});
        lignes.add(new String[]{"Dernieres regles", val(d.dateDernieresRegles())});
        lignes.add(new String[]{"Date prevue accouchement",
                val(d.datePrevueAccouchement())});
        lignes.add(new String[]{"Consentement date", val(p.getConsentementDate())});

        creerFeuille(wb, "Identite et dossier",
                new String[]{"Information", "Valeur"}, lignes, style);
    }

    private void creerFeuilleConsultations(
            Workbook wb, CellStyle style,
            RapportDossierSuiviResponse r) {

        List<String[]> lignes = new ArrayList<>();

        for (ConsultationResponse c : r.consultations()) {
            lignes.add(new String[]{
                    val(c.id()),
                    val(c.dateConsultation()),
                    val(c.typeConsultation()),
                    val(c.professionnelId()),
                    val(c.observations())
            });
        }

        creerFeuille(wb, "Consultations",
                new String[]{"ID", "Date", "Type", "Professionnel ID",
                        "Observations"}, lignes, style);
    }

    private void creerFeuilleEcheances(
            Workbook wb, CellStyle style,
            RapportDossierSuiviResponse r) {

        List<String[]> lignes = new ArrayList<>();

        for (EcheanceSuiviResponse e : r.echeances()) {
            lignes.add(new String[]{
                    val(e.id()),
                    val(e.categorie()),
                    val(e.code()),
                    val(e.dateDebut()),
                    val(e.dateFin()),
                    val(e.statut()),
                    val(e.dateRealisation())
            });
        }

        creerFeuille(wb, "Echeances CPN-VAT",
                new String[]{"ID", "Categorie", "Code",
                        "Date debut", "Date fin", "Statut",
                        "Date realisation"}, lignes, style);
    }

    private void creerFeuilleVaccinationsVat(
            Workbook wb, CellStyle style,
            RapportDossierSuiviResponse r) {

        List<String[]> lignes = new ArrayList<>();

        for (VaccinationResponse v : r.vaccinations()) {
            lignes.add(new String[]{
                    val(v.id()),
                    val(v.codeEcheance()),
                    val(v.dateAdministration()),
                    val(v.numeroLot()),
                    val(v.professionnelPrenom()),
                    val(v.professionnelNom()),
                    val(v.observations())
            });
        }

        creerFeuille(wb, "Vaccinations VAT",
                new String[]{"ID", "Vaccin", "Date administration",
                        "Numero lot", "Prenom professionnel",
                        "Nom professionnel", "Observations"},
                lignes, style);
    }

    private void creerFeuilleNourrissons(
            Workbook wb, CellStyle style,
            RapportDossierSuiviResponse r) {

        List<String[]> lignes = new ArrayList<>();

        for (NourrissonRapportResponse nr : r.nourrissons()) {
            var n = nr.nourrisson();

            lignes.add(new String[]{
                    val(n.id()),
                    val(n.nom()),
                    val(n.sexe()),
                    val(n.poids()),
                    val(n.dateNaissance()),
                    val(n.mereId())
            });
        }

        creerFeuille(wb, "Nourrissons",
                new String[]{"ID", "Nom", "Sexe", "Poids kg",
                        "Date naissance", "ID mere"}, lignes, style);
    }

    private void creerFeuilleCalendrierPev(
            Workbook wb, CellStyle style,
            RapportDossierSuiviResponse r) {

        List<String[]> lignes = new ArrayList<>();

        for (NourrissonRapportResponse nr : r.nourrissons()) {
            for (EcheanceSuiviResponse e : nr.calendrierPev()) {
                lignes.add(new String[]{
                        val(nr.nourrisson().nom()),
                        val(e.id()),
                        val(e.code()),
                        val(e.dateDebut()),
                        val(e.dateFin()),
                        val(e.statut()),
                        val(e.dateRealisation())
                });
            }
        }

        creerFeuille(wb, "Calendrier PEV",
                new String[]{"Nourrisson", "ID echeance", "Vaccin",
                        "Date debut", "Date fin", "Statut",
                        "Date realisation"}, lignes, style);
    }

    private void creerFeuilleVaccinationsPev(
            Workbook wb, CellStyle style,
            RapportDossierSuiviResponse r) {

        List<String[]> lignes = new ArrayList<>();

        for (NourrissonRapportResponse nr : r.nourrissons()) {
            for (VaccinationResponse v : nr.vaccinationsPev()) {
                lignes.add(new String[]{
                        val(nr.nourrisson().nom()),
                        val(v.id()),
                        val(v.codeEcheance()),
                        val(v.dateAdministration()),
                        val(v.numeroLot()),
                        val(v.professionnelPrenom()),
                        val(v.professionnelNom()),
                        val(v.observations())
                });
            }
        }

        creerFeuille(wb, "Vaccinations PEV",
                new String[]{"Nourrisson", "ID vaccination", "Vaccin",
                        "Date administration", "Numero lot",
                        "Prenom professionnel", "Nom professionnel",
                        "Observations"}, lignes, style);
    }

    private void creerFeuille(
            Workbook wb,
            String nom,
            String[] colonnes,
            List<String[]> lignes,
            CellStyle style) {

        Sheet feuille = wb.createSheet(nom);

        Row ligneEntete = feuille.createRow(0);

        for (int i = 0; i < colonnes.length; i++) {
            Cell cellule = ligneEntete.createCell(i);
            cellule.setCellValue(colonnes[i]);
            cellule.setCellStyle(style);
        }

        int index = 1;

        for (String[] donnees : lignes) {
            Row ligne = feuille.createRow(index++);

            for (int i = 0; i < donnees.length; i++) {
                ligne.createCell(i).setCellValue(donnees[i]);
            }
        }

        for (int i = 0; i < colonnes.length; i++) {
            feuille.autoSizeColumn(i);
        }

        feuille.createFreezePane(0, 1);
    }

    private String val(Object valeur) {
        return valeur == null ? "Non renseigne" : valeur.toString();
    }
}