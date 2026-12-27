package safemama.rendezvous.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

import safemama.communication.service.RendezVousCommunicationCallback;

/**
 * Implémentation Module 3 du port RendezVousCommunicationCallback (Module 4).
 * Reçoit les confirmations DTMF 1/2 et les passages en NON_JOINTE et y répond
 * par les méthodes métier du Module 3 (RendezVousVaccinationAscService).
 *
 * Aucun envoi SMS/appel ici : le Module 4 s'en charge en aval.
 */
@ConditionalOnMissingBean(RendezVousCommunicationCallback.class)
@Component
public class RendezVousCommunicationCallbackImpl implements RendezVousCommunicationCallback {

    private static final Logger log = LoggerFactory.getLogger(RendezVousCommunicationCallbackImpl.class);

    private final RendezVousVaccinationAscService rendezVousVaccinationAscService;

    public RendezVousCommunicationCallbackImpl(RendezVousVaccinationAscService rendezVousVaccinationAscService) {
        this.rendezVousVaccinationAscService = rendezVousVaccinationAscService;
    }

    @Override
    public void onPresenceConfirmee(Long rendezVousId) {
        log.info("Rendez-vous {} : présence confirmée par DTMF 1", rendezVousId);
        rendezVousVaccinationAscService.confirmerPresence(rendezVousId, true);
    }

    @Override
    public void onPresenceRefusee(Long rendezVousId) {
        log.info("Rendez-vous {} : présence refusée par DTMF 2", rendezVousId);
        rendezVousVaccinationAscService.refuserPresence(rendezVousId);
    }

    @Override
    public void onPatienteNonJointe(Long rendezVousId) {
        log.info("Rendez-vous {} : patiente non jointe (escalade ASC)", rendezVousId);
        rendezVousVaccinationAscService.confirmerPresence(rendezVousId, false);
    }
}
