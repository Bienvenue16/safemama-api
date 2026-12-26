package com.safemama.chatbot.adapter;

import com.safemama.chatbot.port.CentreSantePort;
import com.safemama.chatbot.port.dto.InfoCsps;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

import java.util.Optional;

public class DefaultCentreSanteAdapter implements CentreSantePort {

    @Override
    public Optional<InfoCsps> trouverCspsPlusProche(Long patienteId) {
        return Optional.of(new InfoCsps(
                "CSPS le plus proche de votre quartier",
                "Zone non géolocalisée (mode autonome)",
                "112"
        ));
    }
}
