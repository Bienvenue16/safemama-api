package safemama.integration;

import safemama.chatbot.model.RoleUtilisateur;
import safemama.chatbot.port.CurrentUserPort;
import safemama.chatbot.port.dto.UtilisateurConnecte;
import safemama.security.config.AuthenticatedUser;
import safemama.security.entity.Role;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class AuthCurrentUserAdapter implements CurrentUserPort {

    @Override
    public UtilisateurConnecte getUtilisateurCourant() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new IllegalStateException("Aucun utilisateur authentifié dans le contexte de sécurité.");
        }
        if (auth.getPrincipal() instanceof AuthenticatedUser user) {
            return new UtilisateurConnecte(
                    user.id(),
                    nomComplet(user),
                    mapRole(user.role()),
                    user.numeroTelephone(),
                    user.fonction()
            );
        }
        throw new IllegalStateException("Principal inattendu dans le contexte de sécurité : " + auth.getPrincipal());
    }

    private String nomComplet(AuthenticatedUser user) {
        return user.numeroTelephone() != null ? user.numeroTelephone() : "Utilisateur " + user.id();
    }

    private RoleUtilisateur mapRole(Role role) {
        if (role == null) {
            return RoleUtilisateur.PATIENTE;
        }
        return switch (role) {
            case ADMIN -> RoleUtilisateur.ADMIN;
            case AGENT_SANTE -> RoleUtilisateur.MEDECIN;
            case ASC -> RoleUtilisateur.AGENT;
            case PATIENTE -> RoleUtilisateur.PATIENTE;
        };
    }
}
