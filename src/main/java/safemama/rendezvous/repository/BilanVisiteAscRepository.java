package safemama.rendezvous.repository;

import safemama.rendezvous.entity.BilanVisiteAsc;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface BilanVisiteAscRepository extends JpaRepository<BilanVisiteAsc, Long> {

    List<BilanVisiteAsc> findByRendezVousId(Long rendezVousId);

    List<BilanVisiteAsc> findByAscId(Long ascId);
}