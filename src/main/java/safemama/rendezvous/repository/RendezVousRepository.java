package safemama.rendezvous.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import safemama.rendezvous.entity.RendezVous;
import safemama.rendezvous.entity.StatutContact;
import safemama.rendezvous.entity.TypeRendezVous;

public interface RendezVousRepository extends JpaRepository<RendezVous, Long> {

    List<RendezVous> findByCspsIdAndTypeRendezVousAndDateHeurePrevueBetween(
            Long cspsId, TypeRendezVous type, LocalDateTime debut, LocalDateTime fin);

    List<RendezVous> findByCspsIdAndStatutContact(Long cspsId, StatutContact statutContact);

    List<RendezVous> findByCspsIdAndStatutContactAndTransmisAscFalse(
            Long cspsId, StatutContact statutContact);

    List<RendezVous> findByCspsIdAndTransmisAscTrue(Long cspsId);

    List<RendezVous> findByDateHeurePrevueBetween(LocalDateTime debut, LocalDateTime fin);

    List<RendezVous> findByCspsIdAndDateHeurePrevueBetween(Long cspsId, LocalDateTime debut, LocalDateTime fin);
}