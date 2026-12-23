
package safemama.suivi.export;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.time.format.DateTimeFormatter;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import org.springframework.stereotype.Component;

import safemama.Entity.Patiente;
import safemama.suivi.dto.ConsultationResponse;
import safemama.suivi.dto.EcheanceSuiviResponse;
import safemama.suivi.dto.NourrissonRapportResponse;
import safemama.suivi.dto.RapportDossierSuiviResponse;
import safemama.suivi.dto.VaccinationResponse;

@Component
public class PdfDossierSuiviGenerator {

    private static final float MARGE = 50;
    private static final float INTERLIGNE = 15;
    private static final int TAILLE_TITRE = 16;
    private static final int TAILLE_SECTION = 12;
    private static final int TAILLE_TEXTE = 9;

    private static final Charset WIN_1252 = Charset.forName("windows-1252");

    private static final PDType1Font POLICE =
            new PDType1Font(Standard14Fonts.FontName.HELVETICA);

    private static final PDType1Font POLICE_GRAS =
            new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

    private static final DateTimeFormatter FORMAT_DATE =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public byte[] generer(
            Patiente patiente,
            RapportDossierSuiviResponse rapport
    ) throws IOException {

        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {

            EtatPdf pdf = new EtatPdf(document);

            pdf.titre("DOSSIER DE SUIVI MATERNEL ET INFANTILE");
            pdf.paragraphe("Document genere le : " + java.time.LocalDate.now().format(FORMAT_DATE));
            pdf.espace(10);

            pdf.section("1. IDENTITE DE LA PATIENTE");
            pdf.ligne("Nom : " + valeur(patiente.getNom()));
            pdf.ligne("Prenom : " + valeur(patiente.getPrenom()));
            pdf.ligne("Age : " + patiente.getAge() + " ans");
            pdf.ligne("Telephone : " + valeur(patiente.getNumeroTelephone()));
            pdf.ligne("Village : " + valeur(patiente.getVillage()));
            pdf.ligne("Adresse : " + valeur(patiente.getAdresse()));
            pdf.ligne("Statut maternite : " + valeur(patiente.getStatutMaternite()));
            pdf.ligne("CSPS ID : " + (
                    patiente.getCsps() != null
                            ? patiente.getCsps().getId()
                            : "Non renseigne"
            ));
            pdf.ligne("Date du consentement : " + valeur(patiente.getConsentementDate()));
            pdf.espace(10);

            pdf.section("2. DOSSIER DE SUIVI");

            if (rapport.dossier() != null) {
                var dossier = rapport.dossier();

                pdf.ligne("Identifiant du dossier : " + dossier.id());
                pdf.ligne("Date de creation : " + valeur(dossier.dateCreation()));
                pdf.ligne("Type de date de reference : " + valeur(dossier.typeDateReference()));
                pdf.ligne("Date de reference : " + valeur(dossier.dateReference()));
                pdf.ligne("Dernieres regles : " + valeur(dossier.dateDernieresRegles()));
                pdf.ligne("Date prevue d'accouchement : " + valeur(dossier.datePrevueAccouchement()));
            } else {
                pdf.paragraphe("Aucun dossier de suivi disponible.");
            }

            pdf.espace(10);

            pdf.section("3. CONSULTATIONS");

            if (rapport.consultations() == null || rapport.consultations().isEmpty()) {
                pdf.paragraphe("Aucune consultation enregistree.");
            } else {
                for (ConsultationResponse consultation : rapport.consultations()) {
                    pdf.ligne(
                            "Consultation #" + consultation.id()
                                    + " - " + valeur(consultation.typeConsultation())
                    );
                    pdf.ligne("Date : " + valeur(consultation.dateConsultation()));
                    pdf.ligne("Professionnel ID : " + valeur(consultation.professionnelId()));
                    pdf.paragraphe("Observations : " + valeur(consultation.observations()));
                    pdf.espace(5);
                }
            }

            pdf.espace(10);

            pdf.section("4. CALENDRIER CPN ET VAT");

            if (rapport.echeances() == null || rapport.echeances().isEmpty()) {
                pdf.paragraphe("Aucune echeance CPN ou VAT enregistree.");
            } else {
                for (EcheanceSuiviResponse echeance : rapport.echeances()) {
                    pdf.ligne(
                            valeur(echeance.categorie())
                                    + " - " + valeur(echeance.code())
                    );
                    pdf.ligne(
                            "Periode : " + valeur(echeance.dateDebut())
                                    + " au " + valeur(echeance.dateFin())
                    );
                    pdf.ligne("Statut : " + valeur(echeance.statut()));
                    pdf.ligne("Date de realisation : " + valeur(echeance.dateRealisation()));
                    pdf.espace(5);
                }
            }

            pdf.espace(10);

            pdf.section("5. VACCINATIONS VAT");

            if (rapport.vaccinations() == null || rapport.vaccinations().isEmpty()) {
                pdf.paragraphe("Aucune vaccination VAT enregistree.");
            } else {
                for (VaccinationResponse vaccination : rapport.vaccinations()) {
                    pdf.ligne("Vaccination : " + valeur(vaccination.codeEcheance()));
                    pdf.ligne("Date d'administration : " + valeur(vaccination.dateAdministration()));
                    pdf.ligne("Numero de lot : " + valeur(vaccination.numeroLot()));
                    pdf.ligne(
                            "Professionnel : "
                                    + valeur(vaccination.professionnelPrenom())
                                    + " " + valeur(vaccination.professionnelNom())
                    );
                    pdf.paragraphe("Observations : " + valeur(vaccination.observations()));
                    pdf.espace(5);
                }
            }

            pdf.espace(10);

            pdf.section("6. NOURRISSONS ET SUIVI PEV");

            if (rapport.nourrissons() == null || rapport.nourrissons().isEmpty()) {
                pdf.paragraphe("Aucun nourrisson enregistre.");
            } else {
                for (NourrissonRapportResponse nourrissonRapport : rapport.nourrissons()) {

                    var nourrisson = nourrissonRapport.nourrisson();

                    pdf.section("Nourrisson : " + valeur(nourrisson.nom()));
                    pdf.ligne("Identifiant : " + nourrisson.id());
                    pdf.ligne("Sexe : " + valeur(nourrisson.sexe()));
                    pdf.ligne("Poids : " + valeur(nourrisson.poids()) + " kg");
                    pdf.ligne("Date de naissance : " + valeur(nourrisson.dateNaissance()));

                    pdf.espace(5);
                    pdf.sousSection("Calendrier PEV");

                    if (nourrissonRapport.calendrierPev() == null
                            || nourrissonRapport.calendrierPev().isEmpty()) {
                        pdf.paragraphe("Aucune echeance PEV enregistree.");
                    } else {
                        for (EcheanceSuiviResponse echeance : nourrissonRapport.calendrierPev()) {
                            pdf.ligne(
                                    valeur(echeance.code())
                                            + " - " + valeur(echeance.statut())
                            );
                            pdf.ligne(
                                    "Periode : " + valeur(echeance.dateDebut())
                                            + " au " + valeur(echeance.dateFin())
                            );
                            pdf.ligne("Date de realisation : " + valeur(echeance.dateRealisation()));
                        }
                    }

                    pdf.espace(5);
                    pdf.sousSection("Vaccinations PEV");

                    if (nourrissonRapport.vaccinationsPev() == null
                            || nourrissonRapport.vaccinationsPev().isEmpty()) {
                        pdf.paragraphe("Aucune vaccination PEV enregistree.");
                    } else {
                        for (VaccinationResponse vaccination : nourrissonRapport.vaccinationsPev()) {
                            pdf.ligne("Vaccin : " + valeur(vaccination.codeEcheance()));
                            pdf.ligne("Date : " + valeur(vaccination.dateAdministration()));
                            pdf.ligne("Lot : " + valeur(vaccination.numeroLot()));
                            pdf.ligne(
                                    "Professionnel : "
                                            + valeur(vaccination.professionnelPrenom())
                                            + " " + valeur(vaccination.professionnelNom())
                            );
                            pdf.paragraphe("Observations : " + valeur(vaccination.observations()));
                            pdf.espace(5);
                        }
                    }

                    pdf.espace(10);
                }
            }

            pdf.terminer();
            document.save(output);

            return output.toByteArray();
        }
    }

    private static String valeur(Object valeur) {
        return valeur == null ? "Non renseigne" : valeur.toString();
    }

    private static class EtatPdf {

        private final PDDocument document;
        private PDPageContentStream contenu;
        private float y;

        private EtatPdf(PDDocument document) throws IOException {
            this.document = document;
            nouvellePage();
        }

        private void terminer() throws IOException {
            if (contenu != null) {
                contenu.close();
                contenu = null;
            }
        }

        private void nouvellePage() throws IOException {

            if (contenu != null) {
                contenu.close();
            }

            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            contenu = new PDPageContentStream(document, page);
            y = page.getMediaBox().getHeight() - MARGE;
        }

        private void titre(String texte) throws IOException {
            ecrire(texte, POLICE_GRAS, TAILLE_TITRE);
            espace(10);
        }

        private void section(String texte) throws IOException {
            if (y < MARGE + 35) {
                nouvellePage();
            }

            ecrire(texte, POLICE_GRAS, TAILLE_SECTION);
            espace(5);
        }

        private void sousSection(String texte) throws IOException {
            ecrire(texte, POLICE_GRAS, TAILLE_TEXTE);
        }

        private void ligne(String texte) throws IOException {
            ecrire(texte, POLICE, TAILLE_TEXTE);
        }

        private void paragraphe(String texte) throws IOException {

            if (texte == null || texte.isBlank()) {
                return;
            }

            String[] mots = compatiblePdf(texte).split("\\s+");
            StringBuilder ligne = new StringBuilder();

            for (String mot : mots) {

                String candidate = ligne.isEmpty()
                        ? mot
                        : ligne + " " + mot;

                float largeur = POLICE.getStringWidth(candidate)
                        * TAILLE_TEXTE / 1000;

                if (largeur > PDRectangle.A4.getWidth() - 2 * MARGE) {
                    if (!ligne.isEmpty()) {
                        ecrire(ligne.toString(), POLICE, TAILLE_TEXTE);
                    }
                    ligne = new StringBuilder(mot);
                } else {
                    ligne = new StringBuilder(candidate);
                }
            }

            if (!ligne.isEmpty()) {
                ecrire(ligne.toString(), POLICE, TAILLE_TEXTE);
            }
        }

        private void ecrire(
                String texte,
                PDType1Font police,
                int taille
        ) throws IOException {

            String texteCompatible = compatiblePdf(texte);

            if (y < MARGE + INTERLIGNE) {
                nouvellePage();
            }

            contenu.beginText();
            contenu.setFont(police, taille);
            contenu.newLineAtOffset(MARGE, y);
            contenu.showText(texteCompatible);
            contenu.endText();

            y -= INTERLIGNE;
        }

        private void espace(float hauteur) {
            y -= hauteur;
        }
    }

    private static String compatiblePdf(String texte) {

        if (texte == null) {
            return "";
        }

        StringBuilder resultat = new StringBuilder();

        for (int i = 0; i < texte.length(); i++) {
            String caractere = String.valueOf(texte.charAt(i));

            resultat.append(
                    WIN_1252.newEncoder().canEncode(caractere)
                            ? caractere
                            : "?"
            );
        }

        return resultat.toString();
    }
}
