package safemama.security.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import safemama.security.entity.JournalAcces;

/**
 * Accès aux données pour le journal des accès et opérations d'audit.
 */
public interface JournalAccesRepository extends JpaRepository<JournalAcces, Long> {

    Page<JournalAcces> findAllByOrderByDateEvenementDesc(Pageable pageable);

    Page<JournalAcces> findByUtilisateurIdOrderByDateEvenementDesc(Long utilisateurId, Pageable pageable);
}