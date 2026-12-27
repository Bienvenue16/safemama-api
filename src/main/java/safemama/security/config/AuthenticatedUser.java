package safemama.security.config;

import java.text.Normalizer;
import java.util.Locale;

import safemama.security.entity.Role;

/**
 * Représentation immuable de l'utilisateur authentifié stockée dans le SecurityContext.
 * Utilisable dans tout contrôleur via @AuthenticationPrincipal pour appliquer
 * les contrôles de périmètre (CSPS, village) contre les failles IDOR/BOLA (ENF-13).
 */
public record AuthenticatedUser(
        Long id,
        String numeroTelephone,
        Role role,
        Long cspsId,
        String village,
        String fonction
) {
    /** Compatibilité : ancienne signature (sans fonction). */
    public AuthenticatedUser(Long id, String numeroTelephone, Role role, Long cspsId, String village) {
        this(id, numeroTelephone, role, cspsId, village, null);
    }

    /**
     * Indique si l'utilisateur connecté est administrateur technique.
     */
    public boolean isAdmin() {
        return this.role == Role.ADMIN;
    }

    /**
     * Vérifie si l'utilisateur a le droit d'accéder aux données d'un CSPS donné.
     * Un administrateur a accès à tous les CSPS ; un agent ou ASC uniquement au sien.
     */
    public boolean canAccessCsps(Long targetCspsId) {
        if (isAdmin()) {
            return true;
        }
        return this.cspsId != null && this.cspsId.equals(targetCspsId);
    }

    /**
     * Indique si l'utilisateur est un médecin (fonction « Médecin » / « Médecin chef » / « Medecin … »).
     * Un agent de santé ordinaire (Sage-femme, Infirmier, Aide-soignant…) n'est PAS médecin
     * et ne peut pas rédiger de conseil éditorial.
     */
    public boolean isMedecin() {
        return estMedecinFonction(fonction);
    }

    /**
     * Normalise la fonction (minuscules, sans accents) et vérifie qu'elle désigne un médecin.
     * Retourne false pour toute fonction inconnue/nulle/blanche.
     */
    public static boolean estMedecinFonction(String fonction) {
        if (fonction == null) {
            return false;
        }
        String normalized = Normalizer.normalize(fonction, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
        return normalized.contains("medecin");
    }
}
