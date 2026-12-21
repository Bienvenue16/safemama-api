package safemama.admin.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import safemama.admin.entity.Csps;

/**
 * Accès aux données pour les centres de santé (CSPS).
 */
public interface CspsRepository extends JpaRepository<Csps, Long> {

    boolean existsByNomIgnoreCaseAndLocaliteIgnoreCase(String nom, String localite);

    boolean existsByNomIgnoreCaseAndLocaliteIgnoreCaseAndIdNot(String nom, String localite, Long id);

    List<Csps> findAllByOrderByNomAsc();

    List<Csps> findByActifTrueOrderByNomAsc();

    long countByActifTrue();
}