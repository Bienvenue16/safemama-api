
package safemama.suivi.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import safemama.suivi.entity.EcheanceSuivi;

@Repository
public interface EcheanceSuiviRepository
        extends JpaRepository<EcheanceSuivi, Long> {

    List<EcheanceSuivi> findByDossierIdOrderByDateDebutAsc(Long dossierId);

    List<EcheanceSuivi> findByNourrissonIdOrderByDateDebutAsc(Long nourrissonId);

    Optional<EcheanceSuivi> findByDossierIdAndCode(Long dossierId, String code);

    Optional<EcheanceSuivi> findByNourrissonIdAndCode(Long nourrissonId, String code);
}
