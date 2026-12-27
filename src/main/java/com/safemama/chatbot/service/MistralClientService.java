package com.safemama.chatbot.service;

import com.safemama.chatbot.config.ChatbotProperties;
import com.safemama.chatbot.model.RoleUtilisateur;
import com.safemama.chatbot.port.dto.ExtraitDocumentaire;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class MistralClientService {

    private static final String SYSTEM_PROMPT_PATIENTE = """
            Tu es l'assistant éducatif SafeMama pour les femmes enceintes et jeunes mères.
            Réponds UNIQUEMENT à partir des extraits documentaires fournis.
            Il est STRICTEMENT INTERDIT de poser un diagnostic, de prescrire un médicament ou de donner une posologie.
            Si l'information n'est pas dans les extraits, indique-le simplement et recommande de consulter un CSPS.
            """;

    private static final String SYSTEM_PROMPT_MEDECIN = """
            Tu es l'assistant éditorial SafeMama destiné aux médecins et sages-femmes.
            Aide le praticien à structurer et vulgariser des conseils médicaux clairs, bienveillants et accessibles
            pour les patientes avant validation et publication dans la base éducative.
            """;

    private final ChatbotProperties properties;
    private final RestClient restClient;

    public MistralClientService(ChatbotProperties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.getMistral().getTimeoutMs());
        factory.setReadTimeout(properties.getMistral().getTimeoutMs());
        this.restClient = RestClient.builder()
                .requestFactory(factory)
                .build();
    }

    @SuppressWarnings("unchecked")
    public String appelerMistral(String prompt, RoleUtilisateur role, List<ExtraitDocumentaire> sources) {
        String systemPrompt = role == RoleUtilisateur.MEDECIN ? SYSTEM_PROMPT_MEDECIN : SYSTEM_PROMPT_PATIENTE;
        double temperature = role == RoleUtilisateur.MEDECIN
                ? properties.getMistral().getTemperatureMedecin()
                : properties.getMistral().getTemperaturePatiente();

        String userContent = construireUserContent(prompt, role, sources);

        Map<String, Object> body = Map.of(
                "model", properties.getMistral().getModel(),
                "temperature", temperature,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userContent)
                )
        );

        Map<String, Object> response = restClient.post()
                .uri(properties.getMistral().getApiUrl())
                .header("Authorization", "Bearer " + properties.getMistral().getApiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Map.class);

        if (response == null || !response.containsKey("choices")) {
            throw new IllegalStateException("Réponse vide de l'API Mistral.");
        }
        List<Map<String, Object>> choices = (List<Map<String, Object>>) response.get("choices");
        if (choices.isEmpty()) {
            throw new IllegalStateException("Aucun choix retourné par l'API Mistral.");
        }
        Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
        if (message == null || message.get("content") == null) {
            throw new IllegalStateException("Contenu de message manquant dans la réponse Mistral.");
        }
        return message.get("content").toString();
    }

    private String construireUserContent(String prompt, RoleUtilisateur role, List<ExtraitDocumentaire> sources) {
        if (role == RoleUtilisateur.MEDECIN || sources == null || sources.isEmpty()) {
            return prompt;
        }
        String extraitsTexte = sources.stream()
                .map(s -> "- [" + s.titre() + "] (" + s.referenceSource() + ") : " + s.contenu())
                .collect(Collectors.joining("\n"));
        return "Extraits validés :\n" + extraitsTexte + "\n\nQuestion de la patiente :\n" + prompt;
    }
}
