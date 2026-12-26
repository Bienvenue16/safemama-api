package safemama.Repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import safemama.Entity.DossierSuivi;

public interface DossierSuiviRepository extends JpaRepository<DossierSuivi, Long> {

    Optional<DossierSuivi> findByPatienteId(Long patienteId);

    boolean existsByPatienteId(Long patienteId);
}