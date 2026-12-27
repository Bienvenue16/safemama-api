package safemama.chatbot.adapter;

import safemama.chatbot.config.ChatbotProperties;
import safemama.chatbot.model.MessageEducatif;
import safemama.chatbot.port.BaseConnaissancePort;
import safemama.chatbot.port.dto.ExtraitDocumentaire;
import safemama.chatbot.repository.MessageEducatifRepository;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.*;

@Component
public class LocalBaseConnaissanceAdapter implements BaseConnaissancePort {

    private final MessageEducatifRepository repository;
    private final ChatbotProperties properties;

    public LocalBaseConnaissanceAdapter(MessageEducatifRepository repository, ChatbotProperties properties) {
        this.repository = repository;
        this.properties = properties;
    }

    @Override
    public List<ExtraitDocumentaire> rechercherContenusPertinents(String question) {
        if (question == null || question.isBlank()) {
            return List.of();
        }
        Set<String> tokens = Arrays.stream(normaliser(question).split("\\W+"))
                .filter(t -> t.length() >= 3)
                .collect(HashSet::new, Set::add, Set::addAll);

        if (tokens.isEmpty()) {
            return List.of();
        }

        List<Scored> scored = new ArrayList<>();
        for (MessageEducatif msg : repository.findByPublieTrue()) {
            int score = calculerScore(msg, tokens);
            if (score > 0) {
                scored.add(new Scored(msg, score));
            }
        }

        return scored.stream()
                .sorted(Comparator.comparingInt(Scored::score).reversed())
                .limit(properties.getRag().getMaxSources())
                .map(s -> new ExtraitDocumentaire(
                        s.msg().getId(),
                        s.msg().getTitre(),
                        s.msg().getContenu(),
                        s.msg().getCategorie(),
                        s.msg().getReferenceSource()
                ))
                .toList();
    }

    private int calculerScore(MessageEducatif msg, Set<String> tokens) {
        String titre = normaliser(msg.getTitre());
        String categorie = normaliser(msg.getCategorie());
        String contenu = normaliser(msg.getContenu());
        int score = 0;
        for (String token : tokens) {
            if (titre.contains(token)) score += 3;
            if (categorie.contains(token)) score += 2;
            if (contenu.contains(token)) score += 1;
        }
        return score;
    }

    private String normaliser(String input) {
        if (input == null) return "";
        String normalized = Normalizer.normalize(input, Normalizer.Form.NFD);
        return normalized.replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private record Scored(MessageEducatif msg, int score) {}
}
