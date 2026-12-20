package safemama.admin.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import safemama.admin.entity.RegleCalendrier;

/**
 * Accès aux données pour les versions des règles du calendrier de suivi.
 */
public interface RegleCalendrierRepository extends JpaRepository<RegleCalendrier, Long> {

    Optional<RegleCalendrier> findByActifTrue();

    Optional<RegleCalendrier> findTopByOrderByVersionDesc();

    List<RegleCalendrier> findAllByOrderByVersionDesc();
}