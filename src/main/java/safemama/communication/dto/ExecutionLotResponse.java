package safemama.communication.dto;

/**
 * Bilan synthétique d'un cycle d'exécution du planificateur (@Scheduled) ou d'un déclenchement manuel.
 */
public record ExecutionLotResponse(
        int traites,
        int envoyes,
        int echoues,
        int reportesHorsPlage,
        int enAttenteParent
) {
}
