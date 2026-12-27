package safemama.integration;

import safemama.admin.dto.CspsResponse;
import safemama.admin.service.CspsService;
import safemama.chatbot.port.CentreSantePort;
import safemama.chatbot.port.dto.InfoCsps;
import safemama.security.config.AuthenticatedUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Adapte le port CentreSantePort du chatbot vers la vraie source administrative
 * (CspsService — ADM-03). Le téléphone du CSPS n'est pas encore stocké en base ;
 * il est donc volontairement laissé null plutôt que d'être inventé (PAT-09).
 */
@Component
public class CspsCentreSanteAdapter implements CentreSantePort {

    private final CspsService cspsService;

    public CspsCentreSanteAdapter(CspsService cspsService) {
        this.cspsService = cspsService;
    }

    @Override
    public Optional<InfoCsps> trouverCspsPlusProche(Long patienteId) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser user && user.cspsId() != null) {
            try {
                CspsResponse csps = cspsService.consulter(user.cspsId());
                if (csps != null) {
                    return Optional.of(new InfoCsps(csps.nom(), csps.localite(), null));
                }
            } catch (RuntimeException ex) {
                // CSPS du compte périmé/inexistant : on bascule sur la liste active
                // plutôt que de faire échouer l'orientation de secours.
            }
        }

        List<CspsResponse> actifs = cspsService.lister(true);
        if (actifs.isEmpty()) {
            return Optional.empty();
        }
        CspsResponse premier = actifs.get(0);
        return Optional.of(new InfoCsps(premier.nom(), premier.localite(), null));
    }
}
