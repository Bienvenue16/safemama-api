package safemama.chatbot.port;

import safemama.chatbot.port.dto.InfoCsps;
import java.util.Optional;

public interface CentreSantePort {
    Optional<InfoCsps> trouverCspsPlusProche(Long patienteId);
}
