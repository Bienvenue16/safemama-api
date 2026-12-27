package safemama.communication.repository;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import safemama.communication.entity.FournisseurCommunication;
import safemama.communication.entity.IncidentFournisseur;

/**
 * Accès aux incidents fournisseurs pour le suivi administrateur (ADM-06 / ENF-19).
 */
public interface IncidentFournisseurRepository extends JpaRepository<IncidentFournisseur, Long> {

    List<IncidentFournisseur> findByOrderByDateIncidentDesc(Pageable pageable);

    List<IncidentFournisseur> findByResoluFalseOrderByDateIncidentDesc();

    long countByResoluFalse();

    boolean existsByFournisseurPrincipalAndResoluFalse(FournisseurCommunication fournisseurPrincipal);
}
