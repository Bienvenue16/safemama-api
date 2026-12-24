package safemama.integration;

import com.safemama.chatbot.model.RoleUtilisateur;
import com.safemama.chatbot.port.CurrentUserPort;
import com.safemama.chatbot.port.dto.UtilisateurConnecte;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import safemama.security.config.AuthenticatedUser;
import safemama.security.entity.Role;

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
                    user.numeroTelephone(),
                    mapRole(user.role())
            );
        }
        throw new IllegalStateException("Principal inattendu dans le contexte de sécurité : " + auth.getPrincipal());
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
