package safemama.admin.service;

import java.time.Instant;

/**
 * Contrat d'intégration (interface Java) permettant au Module 3 (Rendez-vous)
 * de fournir ses indicateurs agrégés au tableau de bord administrateur (ADM-05)
 * sans créer de couplage fort avec le Module 1.
 */
public interface StatistiquesRendezVousProvider {

    long compterRendezVous(Long cspsId, Instant debut, Instant fin);

    double calculerTauxPresencePourcent(Long cspsId, Instant debut, Instant fin);
}