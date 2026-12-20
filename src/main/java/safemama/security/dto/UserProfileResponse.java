package safemama.security.dto;

import java.time.Instant;

import safemama.security.entity.Role;

/**
 * Vue publique et sécurisée d'un compte utilisateur (aucun hash ni donnée interne sensible).
 */
public record UserProfileResponse(
        Long id,
        String nom,
        String prenom,
        String numeroTelephone,
        String email,
        Role role,
        String fonction,
        String village,
        Long cspsId,
        String cspsNom,
        boolean actif,
        boolean doitChangerMotDePasse,
        Instant derniereConnexion
) {
}