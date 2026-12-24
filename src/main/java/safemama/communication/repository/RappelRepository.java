package safemama.communication.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import safemama.communication.entity.FournisseurCommunication;
import safemama.communication.entity.Rappel;
import safemama.communication.entity.StatutExecutionRappel;

/**
 * Accès aux données de la file des rappels (MessageSms et AppelVocal).
 */
public interface RappelRepository extends JpaRepository<Rappel, Long> {

    /**
     * Sélectionne les rappels prêts à être traités par le planificateur (@Scheduled) :
     * - statut PROGRAMME ou ECHEC (avec tentatives restantes),
     * - date de prochaine tentative arrivée à échéance.
     * L'ordre par date de programmation garantit le traitement des SMS avant les appels liés.
     */
    @Query("""
            SELECT r FROM Rappel r
            LEFT JOIN FETCH r.rappelParent
            WHERE r.statutExecution IN :statuts
              AND r.nombreTentatives < r.maxTentatives
              AND (r.prochaineTentative IS NULL OR r.prochaineTentative <= :maintenant)
            ORDER BY r.dateProgrammation ASC, r.id ASC
            """)
    List<Rappel> findRappelsEligibles(
            @Param("statuts") Collection<StatutExecutionRappel> statuts,
            @Param("maintenant") Instant maintenant,
            Pageable pageable
    );

    Optional<Rappel> findByReferenceExterne(String referenceExterne);

    List<Rappel> findByRendezVousIdOrderByDateProgrammationAsc(Long rendezVousId);

    @Query("""
            SELECT r FROM Rappel r
            WHERE (:cspsId IS NULL OR r.cspsId = :cspsId)
              AND (:statut IS NULL OR r.statutExecution = :statut)
              AND (:rendezVousId IS NULL OR r.rendezVousId = :rendezVousId)
            ORDER BY r.dateProgrammation DESC, r.id DESC
            """)
    Page<Rappel> rechercher(
            @Param("cspsId") Long cspsId,
            @Param("statut") StatutExecutionRappel statut,
            @Param("rendezVousId") Long rendezVousId,
            Pageable pageable
    );

    @Query("""
            SELECT COUNT(r) FROM Rappel r
            WHERE r.statutExecution = :statut
              AND (:cspsId IS NULL OR r.cspsId = :cspsId)
              AND (:debut IS NULL OR r.createdAt >= :debut)
              AND (:fin IS NULL OR r.createdAt <= :fin)
            """)
    long countByStatutAndPeriode(
            @Param("statut") StatutExecutionRappel statut,
            @Param("cspsId") Long cspsId,
            @Param("debut") Instant debut,
            @Param("fin") Instant fin
    );

    @Query("""
            SELECT COUNT(r) FROM Rappel r
            WHERE r.basculementSecours = true
              AND (:cspsId IS NULL OR r.cspsId = :cspsId)
              AND (:debut IS NULL OR r.createdAt >= :debut)
              AND (:fin IS NULL OR r.createdAt <= :fin)
            """)
    long countBasculementsSecours(
            @Param("cspsId") Long cspsId,
            @Param("debut") Instant debut,
            @Param("fin") Instant fin
    );

    @Query("""
            SELECT COUNT(r) FROM Rappel r
            WHERE r.fournisseurUtilise = :fournisseur
              AND (:cspsId IS NULL OR r.cspsId = :cspsId)
              AND (:debut IS NULL OR r.createdAt >= :debut)
              AND (:fin IS NULL OR r.createdAt <= :fin)
            """)
    long countByFournisseur(
            @Param("fournisseur") FournisseurCommunication fournisseur,
            @Param("cspsId") Long cspsId,
            @Param("debut") Instant debut,
            @Param("fin") Instant fin
    );
}
