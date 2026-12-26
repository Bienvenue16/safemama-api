package com.safemama.chatbot.port.dto;

import com.safemama.chatbot.model.RoleUtilisateur;

public record UtilisateurConnecte(
        Long id,
        String nomComplet,
        RoleUtilisateur role
) {}
