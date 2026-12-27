package safemama.rendezvous.dto;

public record GroupeVaccinalResume(
        String typeVaccin,
        int effectifEligible,
        int effectifConfirme,
        int minimumFlacon,
        boolean flaconOptimise,
        String messageAlerte
) {}