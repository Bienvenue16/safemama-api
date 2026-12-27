package safemama.admin.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import safemama.admin.entity.RegleCalendrier;

/**
 * Accès aux données pour les versions des règles du calendrier de suivi.
 */
public interface RegleCalendrierRepository extends JpaRepository<RegleCalendrier, Long> {

    @EntityGraph(attributePaths = "modifiePar")
    Optional<RegleCalendrier> findByActifTrue();

    /**
     * Charge la règle active avec un verrou pessimiste en écriture (SELECT ... FOR UPDATE)
     * afin de sérialiser les mises à jour concurrentes (Point A de l'audit).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RegleCalendrier r WHERE r.actif = true")
    Optional<RegleCalendrier> findActiveForUpdate();

    Optional<RegleCalendrier> findTopByOrderByVersionDesc();

    @EntityGraph(attributePaths = "modifiePar")
    List<RegleCalendrier> findAllByOrderByVersionDesc();
}