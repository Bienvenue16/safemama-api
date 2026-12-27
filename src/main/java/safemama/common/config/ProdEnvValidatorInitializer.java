package safemama.common.config;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.core.env.Environment;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.util.StringUtils;

/**
 * Garde de validation de la configuration au démarrage (profil "prod" uniquement).
 *
 * Enregistré comme ApplicationContextInitializer AVANT toute création du contexte :
 * aucune variable critique absente ne doit laisser l'application démarrer dégradée.
 * Le contexte échoue immédiatement au démarrage avec la liste exacte des variables manquantes.
 *
 * Valide :
 *  - base de données (DB_HOST, DB_NAME, DB_USER, DB_PASSWORD)
 *  - sécurité JWT (JWT_SECRET Base64 décodant >= 32 octets)
 *  - communication (COMMUNICATION_WEBHOOK_SECRET + Orange/BBG/Plivo si mode=live)
 *  - chatbot (MISTRAL_API_KEY)
 */
public class ProdEnvValidatorInitializer implements ApplicationContextInitializer {

    private static final Logger log = LoggerFactory.getLogger(ProdEnvValidatorInitializer.class);

    @Override
    public void initialize(org.springframework.context.ConfigurableApplicationContext context) {
        Environment environment = context.getEnvironment();
        if (environment == null || !hasProdProfile((ConfigurableEnvironment) environment)) {
            return; // profil dev/test : aucune validation bloquante
        }

        String communicationMode = environment.getProperty("safemama.communication.mode", "live");

        List<String> critical = new ArrayList<>(List.of(
                EnvVars.DB_HOST,
                EnvVars.DB_NAME,
                EnvVars.DB_USER,
                EnvVars.DB_PASSWORD,
                EnvVars.JWT_SECRET,
                EnvVars.WEBHOOK_SECRET,
                EnvVars.MISTRAL_API_KEY
        ));

        // En mode live, les clés des fournisseurs télécoms sont aussi critiques.
        if ("live".equalsIgnoreCase(communicationMode)) {
            critical.addAll(List.of(
                    EnvVars.ORANGE_CLIENT_ID,
                    EnvVars.ORANGE_CLIENT_SECRET,
                    EnvVars.ORANGE_SENDER_ADDRESS,
                    EnvVars.BBG_API_KEY,
                    EnvVars.PLIVO_AUTH_ID,
                    EnvVars.PLIVO_AUTH_TOKEN,
                    EnvVars.PLIVO_FROM_NUMBER
            ));
        }

        List<String> missing = critical.stream()
                .filter(v -> !StringUtils.hasText(environment.getProperty(v)))
                .sorted()
                .collect(Collectors.toList());

        if (!missing.isEmpty()) {
            throw new IllegalStateException(
                    "Variables d'environnement critiques manquantes au démarrage (profil prod) : "
                            + String.join(", ", missing)
                            + ". Consultez .env.example pour la liste complète et fournissez-les avant le déploiement.");
        }

        // Clé JWT : chaîne Base64 décodant en au moins 32 octets (256 bits).
        String jwtSecret = environment.getProperty(EnvVars.JWT_SECRET);
        try {
            byte[] bytes = Base64.getDecoder().decode(jwtSecret);
            if (bytes.length < 32) {
                throw new IllegalStateException("JWT_SECRET doit décoder en au moins 32 octets (256 bits)");
            }
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("JWT_SECRET doit être une chaîne Base64 valide (au moins 32 octets encodés)", e);
        }

        log.info("Profil prod : paramètres critiques validés ({} variables vérifiées).", critical.size());
    }

    private boolean hasProdProfile(ConfigurableEnvironment environment) {
        return java.util.Arrays.stream(environment.getActiveProfiles())
                .anyMatch(p -> p != null && p.equalsIgnoreCase("prod"));
    }

    /** Noms des variables d'environnement conservés comme constantes explicites. */
    private static final class EnvVars {
        static final String DB_HOST = "DB_HOST";
        static final String DB_NAME = "DB_NAME";
        static final String DB_USER = "DB_USER";
        static final String DB_PASSWORD = "DB_PASSWORD";
        static final String JWT_SECRET = "JWT_SECRET";
        static final String WEBHOOK_SECRET = "COMMUNICATION_WEBHOOK_SECRET";
        static final String MISTRAL_API_KEY = "MISTRAL_API_KEY";
        static final String ORANGE_CLIENT_ID = "ORANGE_SMS_CLIENT_ID";
        static final String ORANGE_CLIENT_SECRET = "ORANGE_SMS_CLIENT_SECRET";
        static final String ORANGE_SENDER_ADDRESS = "ORANGE_SMS_SENDER_ADDRESS";
        static final String BBG_API_KEY = "BBG_SMS_API_KEY";
        static final String PLIVO_AUTH_ID = "PLIVO_AUTH_ID";
        static final String PLIVO_AUTH_TOKEN = "PLIVO_AUTH_TOKEN";
        static final String PLIVO_FROM_NUMBER = "PLIVO_FROM_NUMBER";
    }
}
