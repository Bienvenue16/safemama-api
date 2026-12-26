package com.safemama.chatbot.service;

import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class AnonymisationService {

    private static final Pattern BURKINA_PHONE = Pattern.compile("(\\+226[\\s.-]?)?(?:\\d[\\s.-]?){8}\\b");
    private static final Pattern EMAIL = Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}");

    public String anonymiser(String texte, String nomComplet) {
        if (texte == null || texte.isBlank()) {
            return "";
        }
        String result = BURKINA_PHONE.matcher(texte).replaceAll("[TELEPHONE]");
        result = EMAIL.matcher(result).replaceAll("[EMAIL]");

        if (nomComplet != null && !nomComplet.isBlank()) {
            String fullNormalized = normaliser(nomComplet);
            String[] parts = nomComplet.trim().split("\\s+");
            for (String part : parts) {
                if (part.length() >= 2) {
                    result = masquerTerme(result, part);
                }
            }
            if (!fullNormalized.isBlank()) {
                result = masquerTerme(result, nomComplet.trim());
            }
        }
        return result;
    }

    private String masquerTerme(String texte, String terme) {
        String regex = "(?i)\\b" + Pattern.quote(terme) + "\\b";
        return texte.replaceAll(regex, "[NOM]");
    }

    private String normaliser(String input) {
        return Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}
