package com.safemama.chatbot.service;

import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class GardeFouService {

    private static final List<String> TERMES_INTERDITS = List.of(
            "diagnostic",
            "je diagnostique",
            "je vous prescris",
            "prescription",
            "posologie",
            "ordonnance",
            "traitement recommande",
            "vous souffrez de"
    );

    private static final Pattern DOSAGE_PATTERN =
            Pattern.compile("\\b\\d+\\s?(mg|ml|g|comprimes?|gelules?|cuilleres?)\\b");

    public boolean estConforme(String reponse) {
        if (reponse == null || reponse.isBlank()) {
            return false;
        }
        String normalized = normaliser(reponse);
        for (String interdit : TERMES_INTERDITS) {
            if (normalized.contains(interdit)) {
                return false;
            }
        }
        return !DOSAGE_PATTERN.matcher(normalized).find();
    }

    private String normaliser(String input) {
        return Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}
