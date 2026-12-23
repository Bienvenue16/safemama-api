package safemama.integration;

import com.safemama.chatbot.port.CentreSantePort;
import com.safemama.chatbot.port.dto.InfoCsps;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import safemama.admin.repository.CspsRepository;
import safemama.security.config.AuthenticatedUser;

import java.util.Optional;

@Component
public class CspsCentreSanteAdapter implements CentreSantePort {

    private final CspsRepository cspsRepository;

    public CspsCentreSanteAdapter(CspsRepository cspsRepository) {
        this.cspsRepository = cspsRepository;
    }

    @Override
    public Optional<InfoCsps> trouverCspsPlusProche(Long patienteId) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser user && user.cspsId() != null) {
            return cspsRepository.findById(user.cspsId())
                    .map(csps -> new InfoCsps(csps.getNom(), csps.getLocalite(), "112"));
        }
        return cspsRepository.findByActifTrueOrderByNomAsc().stream()
                .findFirst()
                .map(csps -> new InfoCsps(csps.getNom(), csps.getLocalite(), "112"));
    }
}
