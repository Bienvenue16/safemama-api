package safemama.communication.service;

/**
 * Port d'intégration découplé vers le Module 3 (Rendez-vous, vaccination, ASC).
 * Le Module 3 fournit un @Component implémentant cette interface (ex. déléguant à
 * RendezVousVaccinationAscService.confirmerPresence) afin de recevoir automatiquement
 * les confirmations DTMF (touche 1/2) et les passages en "NON_JOINTE".
 *
 * Tant que le Module 3 n'est pas branché, le Module 4 fonctionne sans erreur grâce à ObjectProvider.
 */
public interface RendezVousCommunicationCallback {

    /** La patiente a confirmé sa présence via l'appel vocal (touche 1). */
    void onPresenceConfirmee(Long rendezVousId);

    /** La patiente a indiqué ne pas pouvoir venir via l'appel vocal (touche 2) — mais a été jointe. */
    void onPresenceRefusee(Long rendezVousId);

    /** Toutes les tentatives d'appel vers la patiente ont échoué : statut NON_JOINTE (pour relais ASC). */
    void onPatienteNonJointe(Long rendezVousId);
}
