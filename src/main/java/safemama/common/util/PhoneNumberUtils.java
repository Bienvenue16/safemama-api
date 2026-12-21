package safemama.common.util;

import java.util.regex.Pattern;

import safemama.common.exception.BusinessException;

/**
 * Utilitaire de validation et de normalisation des numéros de téléphone (format Burkina Faso +226).
 * Garantit un format unique en base de données afin d'éviter les doublons et erreurs de connexion.
 */
public final class PhoneNumberUtils {

    private static final String COUNTRY_PREFIX = "+226";
    private static final Pattern LOCAL_8_DIGITS = Pattern.compile("^\\d{8}$");
    private static final Pattern PREFIX_226 = Pattern.compile("^226\\d{8}$");
    private static final Pattern PREFIX_00226 = Pattern.compile("^00226\\d{8}$");
    private static final Pattern NORMALIZED_BF = Pattern.compile("^\\+226\\d{8}$");

    private PhoneNumberUtils() {
        // Classe utilitaire non instanciable
    }

    /**
     * Nettoie et normalise un numéro au format "+226XXXXXXXX".
     * Lève une BusinessException si le format est invalide.
     */
    public static String normalize(String rawPhone) {
        if (rawPhone == null || rawPhone.isBlank()) {
            throw new BusinessException("Le numéro de téléphone est obligatoire");
        }

        // Supprime espaces, tirets et points saisis par l'utilisateur
        String cleaned = rawPhone.trim().replaceAll("[\\s.-]", "");

        if (LOCAL_8_DIGITS.matcher(cleaned).matches()) {
            return COUNTRY_PREFIX + cleaned;
        }
        if (PREFIX_226.matcher(cleaned).matches()) {
            return "+" + cleaned;
        }
        if (PREFIX_00226.matcher(cleaned).matches()) {
            return COUNTRY_PREFIX + cleaned.substring(5);
        }
        if (NORMALIZED_BF.matcher(cleaned).matches()) {
            return cleaned;
        }

        throw new BusinessException("Le numéro de téléphone doit contenir 8 chiffres (indicatif +226)");
    }
}