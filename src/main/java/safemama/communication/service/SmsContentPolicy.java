package safemama.communication.service;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import safemama.common.exception.BusinessException;
import safemama.communication.exception.ConfidentialiteCommunicationException;

/**
 * Garantit la conformité des contenus SMS et vocaux avec les exigences SafeMama :
 * 1. Confidentialité stricte (PAT-09 / ENF-15 / ENF-51) : blocage des termes médicaux sensibles
 *    (téléphones souvent partagés avec l'entourage).
 * 2. Encodage GSM-7 strict (PAT-03) : suppression des accents et caractères Unicode qui feraient
 *    basculer le SMS en UCS-2 (70 caractères max par segment, coût multiplié).
 * 3. Plafond strict de 160 caractères par SMS (PAT-03).
 */
@Component
public class SmsContentPolicy {

    public static final int SMS_MAX_LENGTH = 160;
    public static final int VOICE_SCRIPT_MAX_LENGTH = 400;

    private static final Pattern COMBINING_DIACRITICS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
    private static final Pattern NON_GSM_SAFE_CHARS = Pattern.compile("[^A-Za-z0-9 .,;:!?/()'+\\-@\"]");
    private static final Pattern MULTIPLE_SPACES = Pattern.compile("\\s+");

    /**
     * Liste de mots/expressions médicaux sensibles interdits dans tout SMS ou appel vocal (PAT-09).
     * La vérification s'effectue après normalisation sans accents et en minuscules.
     */
    private static final List<Pattern> TERMES_MEDICAUX_INTERDITS = List.of(
            Pattern.compile("\\bsaignement(s)?\\b"),
            Pattern.compile("\\bhemorragie(s)?\\b"),
            Pattern.compile("\\bperte(s)?\\s+de\\s+sang\\b"),
            Pattern.compile("\\bvih\\b"),
            Pattern.compile("\\bsida\\b"),
            Pattern.compile("\\bseropositif\\b"),
            Pattern.compile("\\bseropositive\\b"),
            Pattern.compile("\\bavortement(s)?\\b"),
            Pattern.compile("\\bfausse(s)?\\s+couche(s)?\\b"),
            Pattern.compile("\\beclampsie\\b"),
            Pattern.compile("\\bpre[-\\s]?eclampsie\\b"),
            Pattern.compile("\\bdiagnostic(s)?\\b"),
            Pattern.compile("\\bsymptome(s)?\\b"),
            Pattern.compile("\\bpaludisme\\b"),
            Pattern.compile("\\banemie\\b"),
            Pattern.compile("\\bhypertension\\b"),
            Pattern.compile("\\binfection(s)?\\b"),
            Pattern.compile("\\bdiabete\\b"),
            Pattern.compile("\\bfievre(s)?\\b"),
            Pattern.compile("\\bconvulsion(s)?\\b"),
            Pattern.compile("\\boedeme(s)?\\b"),
            Pattern.compile("\\bperte(s)?\\s+des\\s+eaux\\b"),
            Pattern.compile("\\brupture\\s+des\\s+membranes\\b"),
            Pattern.compile("\\bgrossesse\\s+a\\s+risque\\b"),
            Pattern.compile("\\bhepatite\\b"),
            Pattern.compile("\\bsyphilis\\b"),
            Pattern.compile("\\btuberculose\\b"),
            Pattern.compile("\\bpositif\\s+au\\s+test\\b"),
            Pattern.compile("\\bresultat(s)?\\s+d'analyse\\b")
    );

    /**
     * Convertit un texte en ASCII/GSM-7 sûr (supprime ê, â, î, ô, û, ç, é, è, à, guillemets typographiques, emojis)
     * afin de rester sur 1 seul segment SMS de 160 caractères.
     */
    public String normaliserGsm7(String texteBrut) {
        if (texteBrut == null) {
            return "";
        }
        String prepared = texteBrut
                .replace('\u00A0', ' ')
                .replace("«", "\"")
                .replace("»", "\"")
                .replace("“", "\"")
                .replace("”", "\"")
                .replace("’", "'")
                .replace("‘", "'")
                .replace("œ", "oe")
                .replace("Œ", "OE")
                .replace("æ", "ae")
                .replace("Æ", "AE")
                .replace("–", "-")
                .replace("—", "-");

        String decomposed = Normalizer.normalize(prepared, Normalizer.Form.NFD);
        String withoutAccents = COMBINING_DIACRITICS.matcher(decomposed).replaceAll("");
        String safeChars = NON_GSM_SAFE_CHARS.matcher(withoutAccents).replaceAll("");
        return MULTIPLE_SPACES.matcher(safeChars).replaceAll(" ").trim();
    }

    /**
     * Vérifie qu'un message (SMS ou script vocal) ne contient aucune donnée médicale sensible (PAT-09).
     */
    public void verifierConfidentialite(String texte) {
        if (texte == null || texte.isBlank()) {
            return;
        }
        String normalizedLower = normaliserGsm7(texte).toLowerCase(Locale.ROOT);
        for (Pattern pattern : TERMES_MEDICAUX_INTERDITS) {
            if (pattern.matcher(normalizedLower).find()) {
                throw new ConfidentialiteCommunicationException(
                        "Le message contient une information médicale sensible interdite dans un SMS ou appel (PAT-09)"
                );
            }
        }
    }

    /**
     * Valide et normalise un contenu SMS saisi manuellement (strictement <= 160 caractères GSM-7).
     */
    public String validerEtNormaliserSms(String texteBrut) {
        if (texteBrut == null || texteBrut.isBlank()) {
            throw new BusinessException("Le contenu du SMS est obligatoire");
        }
        verifierConfidentialite(texteBrut);
        String gsm7 = normaliserGsm7(texteBrut);
        if (gsm7.isBlank()) {
            throw new BusinessException("Le contenu du SMS ne peut pas être vide après normalisation GSM-7");
        }
        if (gsm7.length() > SMS_MAX_LENGTH) {
            throw new BusinessException(
                    "Le SMS dépasse la limite stricte de " + SMS_MAX_LENGTH
                            + " caractères (" + gsm7.length() + " caractères après normalisation GSM-7)"
            );
        }
        return gsm7;
    }

    /**
     * Construit le SMS standardisé de rappel de rendez-vous (PAT-03), garanti GSM-7,
     * sans donnée médicale et toujours <= 160 caractères.
     */
    public String construireSmsRendezVous(String dateJour, String heure, String nomCsps, String documentsAApporter) {
        verifierConfidentialite(dateJour);
        verifierConfidentialite(heure);
        verifierConfidentialite(nomCsps);
        verifierConfidentialite(documentsAApporter);

        String cspsClean = normaliserGsm7(nomCsps);
        String docsClean = (documentsAApporter == null || documentsAApporter.isBlank())
                ? "Apportez votre carnet bleu"
                : normaliserGsm7(documentsAApporter);
        String dateClean = normaliserGsm7(dateJour);
        String heureClean = normaliserGsm7(heure);

        String fullMessage = "SafeMama: RDV le " + dateClean + " a " + heureClean
                + " au " + cspsClean + ". " + docsClean + ". Un appel suivra pour confirmer.";

        if (fullMessage.length() <= SMS_MAX_LENGTH) {
            return fullMessage;
        }

        // Variante compacte si le nom du CSPS ou les documents sont longs
        String compactMessage = "SafeMama: RDV " + dateClean + " " + heureClean
                + " au " + cspsClean + ". " + docsClean + ".";
        if (compactMessage.length() <= SMS_MAX_LENGTH) {
            return compactMessage;
        }

        return compactMessage.substring(0, SMS_MAX_LENGTH - 3).trim() + "...";
    }

    /**
     * Construit le script vocal court (<= 30 secondes) pour la confirmation patiente (PAT-04).
     */
    public String construireScriptAppelPatiente(String dateJour, String heure, String nomCsps, String documentsAApporter) {
        verifierConfidentialite(dateJour);
        verifierConfidentialite(heure);
        verifierConfidentialite(nomCsps);
        verifierConfidentialite(documentsAApporter);

        String docs = (documentsAApporter == null || documentsAApporter.isBlank())
                ? "Pensez a apporter votre carnet bleu."
                : documentsAApporter.trim();

        String script = "Bonjour, ici SafeMama du " + nomCsps.trim()
                + ". Vous avez un rendez-vous le " + dateJour.trim() + " a " + heure.trim()
                + ". " + docs
                + " Tapez 1 si vous venez, ou tapez 2 si vous ne pouvez pas venir.";
        return tronquerScript(script);
    }

    /**
     * Construit le script vocal d'information pour l'accompagnant (ACC-01), sans donnée médicale (PAT-09).
     */
    public String construireScriptAppelAccompagnant(String dateJour, String heure, String nomCsps, String documentsAApporter) {
        verifierConfidentialite(dateJour);
        verifierConfidentialite(heure);
        verifierConfidentialite(nomCsps);
        verifierConfidentialite(documentsAApporter);

        String docs = (documentsAApporter == null || documentsAApporter.isBlank())
                ? "Merci d'apporter le carnet bleu."
                : documentsAApporter.trim();

        String script = "Bonjour, ici SafeMama du " + nomCsps.trim()
                + ". Merci de rappeler a votre proche son rendez-vous au centre le "
                + dateJour.trim() + " a " + heure.trim() + ". " + docs;
        return tronquerScript(script);
    }

    /**
     * Construit le script vocal d'alerte critique (Module 5 -> Module 4), garanti sans symptôme ni diagnostic (PAT-09).
     */
    public String construireScriptAlerteCritique(String nomCsps) {
        String centre = (nomCsps == null || nomCsps.isBlank())
                ? "votre centre de sante"
                : nomCsps.trim();
        verifierConfidentialite(centre);

        String script = "Bonjour, ici SafeMama. Le centre " + centre
                + " souhaite vous joindre rapidement pour votre suivi. "
                + "Merci de passer au centre ou de contacter un agent des que possible.";
        return tronquerScript(script);
    }

    private String tronquerScript(String script) {
        String clean = MULTIPLE_SPACES.matcher(script).replaceAll(" ").trim();
        if (clean.length() <= VOICE_SCRIPT_MAX_LENGTH) {
            return clean;
        }
        return clean.substring(0, VOICE_SCRIPT_MAX_LENGTH - 3).trim() + "...";
    }
}
