
package safemama.suivi.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import safemama.suivi.entity.Vaccination;

@Repository
public interface VaccinationRepository
        extends JpaRepository<Vaccination, Long> {

    Optional<Vaccination> findByEcheanceId(Long echeanceId);

    List<Vaccination> findByEcheanceDossierIdOrderByDateAdministrationDesc(
            Long dossierId);

    List<Vaccination> findByEcheanceNourrissonIdOrderByDateAdministrationDesc(
            Long nourrissonId);
}
