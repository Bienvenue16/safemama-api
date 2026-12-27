
package safemama.patiente.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import safemama.Entity.SexeNourrisson;

public record NourrissonResponse(
        Long id,
        Long mereId,
        String nom,
        SexeNourrisson sexe,
        BigDecimal poids,
        LocalDate dateNaissance,
        Instant createdAt
) {}
