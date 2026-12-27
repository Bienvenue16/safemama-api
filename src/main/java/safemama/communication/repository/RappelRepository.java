package safemama.communication.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import safemama.communication.entity.Rappel;
import safemama.communication.entity.StatutExecutionRappel;

/**
 * Accès aux données de la file des rappels (MessageSms et AppelVocal).
 *
 * Étend JpaSpecificationExecutor<Rappel> afin de construire dynamiquement les filtres optionnels
 * (cspsId, statut, rendezVousId, période debut/fin) sans jamais envoyer de paramètre NULL non typé
 * à PostgreSQL (évite l'erreur PostgreSQL "could not determine data type of parameter").
 */
public interface RappelRepository extends JpaRepository<Rappel, Long>, JpaSpecificationExecutor<Rappel> {

    /**
     * Sélectionne les identifiants des rappels prêts à être traités globalement (@Scheduled / ADMIN).
     * L'ordre par date de programmation garantit le traitement des SMS avant les appels liés.
     */
    @Query("""
            SELECT r.id FROM Rappel r
            WHERE r.statutExecution IN :statuts
              AND r.nombreTentatives < r.maxTentatives
              AND (r.prochaineTentative IS NULL OR r.prochaineTentative <= :maintenant)
            ORDER BY r.dateProgrammation ASC, r.id ASC
            """)
    List<Long> findEligibleIds(
            @Param("statuts") Collection<StatutExecutionRappel> statuts,
            @Param("maintenant") Instant maintenant,
            Pageable pageable
    );

    /**
     * Variante cloisonnée à un CSPS précis (anti-IDOR lorsqu'un AGENT_SANTE déclenche la file).
     */
    @Query("""
            SELECT r.id FROM Rappel r
            WHERE r.cspsId = :cspsId
              AND r.statutExecution IN :statuts
              AND r.nombreTentatives < r.maxTentatives
              AND (r.prochaineTentative IS NULL OR r.prochaineTentative <= :maintenant)
            ORDER BY r.dateProgrammation ASC, r.id ASC
            """)
    List<Long> findEligibleIdsForCsps(
            @Param("cspsId") Long cspsId,
            @Param("statuts") Collection<StatutExecutionRappel> statuts,
            @Param("maintenant") Instant maintenant,
            Pageable pageable
    );

    /**
     * Verrou pessimiste sur une ligne unique (sans LEFT JOIN -> 100 % compatible PostgreSQL FOR UPDATE et H2).
     * Empêche un double envoi simultané entre le planificateur @Scheduled et un appel REST concurrent.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Rappel r WHERE r.id = :id")
    Optional<Rappel> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Rappel r WHERE r.referenceExterne = :referenceExterne")
    Optional<Rappel> findByReferenceExterneForUpdate(@Param("referenceExterne") String referenceExterne);

    List<Rappel> findByRendezVousIdOrderByDateProgrammationAsc(Long rendezVousId);
}
