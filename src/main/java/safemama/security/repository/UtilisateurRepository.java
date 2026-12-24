package safemama.security.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import safemama.security.entity.Role;
import safemama.security.entity.Utilisateur;

/**
 * Accès aux données pour l'entité commune Utilisateur.
 */
public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {

    Optional<Utilisateur> findByNumeroTelephone(String numeroTelephone);

    Optional<Utilisateur> findByEmailIgnoreCase(String email);

    boolean existsByNumeroTelephone(String numeroTelephone);

    boolean existsByNumeroTelephoneAndIdNot(String numeroTelephone, Long id);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    boolean existsByRole(Role role);

    @EntityGraph(attributePaths = "csps")
    List<Utilisateur> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = "csps")
    List<Utilisateur> findByRoleOrderByNomAscPrenomAsc(Role role);

    @EntityGraph(attributePaths = "csps")
    List<Utilisateur> findByCspsIdOrderByNomAscPrenomAsc(Long cspsId);

    long countByRole(Role role);

    long countByRoleAndActifTrue(Role role);

    long countByRoleAndCspsId(Role role, Long cspsId);

    long countByRoleAndCreatedAtBetween(Role role, Instant debut, Instant fin);

    long countByRoleAndCspsIdAndCreatedAtBetween(Role role, Long cspsId, Instant debut, Instant fin);
        @EntityGraph(attributePaths = "csps")
    Optional<Utilisateur> findWithCspsById(Long id);
    
    long countByRoleAndCspsIdAndActifTrue(Role role, Long cspsId);
}