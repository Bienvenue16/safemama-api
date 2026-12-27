package com.safemama.chatbot.port;

import com.safemama.chatbot.port.dto.InfoCsps;
import java.util.Optional;

public interface CentreSantePort {
    Optional<InfoCsps> trouverCspsPlusProche(Long patienteId);
}
