package safemama.rendezvous.dto;

import safemama.rendezvous.entity.StatutVisiteAsc;

public record BilanAscRequest(
        Long ascId,
        StatutVisiteAsc statutVisite,
        String observations
) {}