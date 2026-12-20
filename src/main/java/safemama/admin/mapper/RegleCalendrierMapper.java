package safemama.admin.mapper;

import org.springframework.stereotype.Component;

import safemama.admin.dto.RegleCalendrierResponse;
import safemama.admin.entity.RegleCalendrier;
import safemama.security.entity.Utilisateur;

/**
 * Convertit l'entité RegleCalendrier en DTO de sortie.
 */
@Component
public class RegleCalendrierMapper {

    public RegleCalendrierResponse toResponse(RegleCalendrier regle) {
        Utilisateur auteur = regle.getModifiePar();
        String nomComplet = auteur != null ? auteur.getPrenom() + " " + auteur.getNom() : "Système (défaut)";
        return new RegleCalendrierResponse(
                regle.getId(),
                regle.getVersion(),
                regle.getNombreCpn(),
                regle.getNombreCpnCles(),
                regle.getIntervalleCpnJours(),
                regle.getIntervalleCpnCleJours(),
                regle.getDelaiRattrapageMemeMoisJours(),
                regle.getDelaiRattrapageHorsMoisJours(),
                regle.getSeuilAlerteRetardJours(),
                regle.getDescription(),
                regle.isActif(),
                auteur != null ? auteur.getId() : null,
                nomComplet,
                regle.getCreatedAt()
        );
    }
}