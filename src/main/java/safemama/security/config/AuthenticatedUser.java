package safemama.security.config;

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
        String village
) {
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
}