package safemama.suivi.dto;

import java.time.Instant;
import java.time.LocalDate;

import safemama.Entity.TypeDateReference;

public record DossierSuiviResponse(

        Long id,

        Long patienteId,

        LocalDate dateCreation,

        TypeDateReference typeDateReference,

        LocalDate dateReference,

        LocalDate dateDernieresRegles,

        LocalDate datePrevueAccouchement,

        Instant createdAt,

        Instant updatedAt

) {
}