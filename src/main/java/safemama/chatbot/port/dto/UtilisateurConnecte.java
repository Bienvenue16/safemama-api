package safemama.chatbot.port.dto;

import safemama.chatbot.model.RoleUtilisateur;

/**
 * Représentation de l'utilisateur courant côté Module 6 (Chatbot),
 * dérivée du principal authentifié (AuthenticatedUser).
 * La fonction métier (ex. « Médecin », « Sage-femme ») est propagée pour
 * que seule une fonction de type médecin puisse rédiger de conseil éditorial.
 */
public record UtilisateurConnecte(
        Long id,
        String nomComplet,
        RoleUtilisateur role,
        String telephone,
        String fonction
) {
    /** Compatibilité : ancienne signature (sans fonction). */
    public UtilisateurConnecte(Long id, String nomComplet, RoleUtilisateur role, String telephone) {
        this(id, nomComplet, role, telephone, null);
    }

    /** Compatibilité : ancienne signature (3 arguments, anciennement utilisé pour les tests). */
    public UtilisateurConnecte(Long id, String nomComplet, RoleUtilisateur role) {
        this(id, nomComplet, role, null, null);
    }

    /**
     * Indique si la fonction métier désigne un médecin (ex. « Médecin », « Médecin chef »).
     * Contrairement au rôle applicatif (AGENT_SANTE), cette fonction ne s'applique
     * qu'au médecin — et non à n'importe quel agent de santé.
     */
    public boolean isMedecin() {
        return safemama.security.config.AuthenticatedUser.estMedecinFonction(fonction);
    }
}
