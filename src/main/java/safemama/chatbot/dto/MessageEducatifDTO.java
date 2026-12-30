package safemama.chatbot.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record MessageEducatifDTO(
        UUID id,
        String titre,
        String contenu,
        String categorie,
        String referenceSource,
        boolean publie,
        Long medecinAuteurId,
        LocalDateTime datePublication,
        String auteurNom,
        String auteurFonction
) {}
