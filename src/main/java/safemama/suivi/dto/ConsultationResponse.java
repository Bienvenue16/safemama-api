package safemama.suivi.dto;

import java.time.Instant;
import java.time.LocalDate;

import safemama.Entity.TypeConsultation;

public record ConsultationResponse(
        Long id,
        Long dossierId,
        LocalDate dateConsultation,
        TypeConsultation typeConsultation,
        String observations,
        Long professionnelId,
        Instant createdAt
) {
}