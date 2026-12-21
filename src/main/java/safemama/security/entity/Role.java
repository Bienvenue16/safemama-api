package safemama.security.entity;

/**
 * Rôles applicatifs utilisés pour le contrôle d'accès par rôle (RBAC).
 */
public enum Role {
    PATIENTE,
    AGENT_SANTE,
    ASC,
    ADMIN;

    /**
     * Retourne le nom d'autorité attendu par Spring Security (ex. "ROLE_ADMIN"),
     * utilisé par @PreAuthorize("hasRole('ADMIN')").
     */
    public String asAuthority() {
        return "ROLE_" + this.name();
    }
}