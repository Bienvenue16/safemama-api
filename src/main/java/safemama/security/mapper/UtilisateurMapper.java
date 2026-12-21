package safemama.security.mapper;

import org.springframework.stereotype.Component;

import safemama.admin.entity.Csps;
import safemama.security.dto.UserProfileResponse;
import safemama.security.entity.Utilisateur;

/**
 * Convertit l'entité Utilisateur en DTO de sortie sécurisé.
 */
@Component
public class UtilisateurMapper {

    public UserProfileResponse toProfileResponse(Utilisateur utilisateur) {
        Csps csps = utilisateur.getCsps();
        return new UserProfileResponse(
                utilisateur.getId(),
                utilisateur.getNom(),
                utilisateur.getPrenom(),
                utilisateur.getNumeroTelephone(),
                utilisateur.getEmail(),
                utilisateur.getRole(),
                utilisateur.getFonction(),
                utilisateur.getVillage(),
                csps != null ? csps.getId() : null,
                csps != null ? csps.getNom() : null,
                utilisateur.isActif(),
                utilisateur.isDoitChangerMotDePasse(),
                utilisateur.getDerniereConnexion()
        );
    }
}