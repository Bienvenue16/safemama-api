package com.safemama.chatbot.adapter;

import com.safemama.chatbot.model.RoleUtilisateur;
import com.safemama.chatbot.port.CurrentUserPort;
import com.safemama.chatbot.port.dto.UtilisateurConnecte;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

public class DefaultCurrentUserAdapter implements CurrentUserPort {

    @Override
    public UtilisateurConnecte getUtilisateurCourant() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new IllegalStateException("Aucun utilisateur authentifié dans le contexte de sécurité.");
        }

        RoleUtilisateur role = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .map(this::mapRole)
                .findFirst()
                .orElse(RoleUtilisateur.PATIENTE);

        long id = Math.abs((long) auth.getName().hashCode());
        return new UtilisateurConnecte(id, auth.getName(), role);
    }

    private RoleUtilisateur mapRole(String authority) {
        return switch (authority) {
            case "ROLE_ADMIN" -> RoleUtilisateur.ADMIN;
            case "ROLE_MEDECIN" -> RoleUtilisateur.MEDECIN;
            case "ROLE_AGENT" -> RoleUtilisateur.AGENT;
            default -> RoleUtilisateur.PATIENTE;
        };
    }
}
