package safemama.rendezvous.service;

import java.time.Instant;

import org.springframework.stereotype.Component;

import safemama.admin.service.StatistiquesRendezVousProvider;

@Component
public class RendezVousStatistiquesProviderImpl implements StatistiquesRendezVousProvider {

    private final RendezVousVaccinationAscService rendezVousVaccinationAscService;

    public RendezVousStatistiquesProviderImpl(RendezVousVaccinationAscService rendezVousVaccinationAscService) {
        this.rendezVousVaccinationAscService = rendezVousVaccinationAscService;
    }

    @Override
    public long compterRendezVous(Long cspsId, Instant debut, Instant fin) {
        return rendezVousVaccinationAscService.compterRendezVous(cspsId, debut, fin);
    }

    @Override
    public double calculerTauxPresencePourcent(Long cspsId, Instant debut, Instant fin) {
        return rendezVousVaccinationAscService.calculerTauxPresencePourcent(cspsId, debut, fin);
    }
}