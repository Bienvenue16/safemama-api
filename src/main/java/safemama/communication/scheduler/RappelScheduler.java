package safemama.communication.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import safemama.communication.dto.ExecutionLotResponse;
import safemama.communication.service.RappelOrchestratorService;

/**
 * Planificateur périodique (@Scheduled) chargé de traiter la file des rappels SMS/Appels
 * et de reprendre automatiquement les envois en échec dès que leur délai d'attente est écoulé.
 */
@Component
@ConditionalOnProperty(
        name = "safemama.communication.scheduler.enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class RappelScheduler {

    private static final Logger log = LoggerFactory.getLogger(RappelScheduler.class);

    private final RappelOrchestratorService orchestratorService;

    public RappelScheduler(RappelOrchestratorService orchestratorService) {
        this.orchestratorService = orchestratorService;
    }

    @Scheduled(fixedDelayString = "${safemama.communication.scheduler.fixed-delay-ms:30000}")
    public void traiterFileRappels() {
        ExecutionLotResponse bilan = orchestratorService.executerRappelsEligibles();
        if (bilan.traites() > 0) {
            log.info("Cycle planificateur rappels : traités={}, envoyés={}, échecs={}, horsPlage={}, enAttenteParent={}",
                    bilan.traites(), bilan.envoyes(), bilan.echoues(),
                    bilan.reportesHorsPlage(), bilan.enAttenteParent());
        }
    }
}
