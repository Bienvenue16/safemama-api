package safemama.communication.repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;

import jakarta.persistence.criteria.Predicate;
import safemama.communication.entity.FournisseurCommunication;
import safemama.communication.entity.Rappel;
import safemama.communication.entity.StatutExecutionRappel;

/**
 * Spécifications JPA dynamiques pour interroger la table "rappels".
 * Évite tout paramètre NULL non typé dans les requêtes SQL (compatibilité garantie PostgreSQL 17 et H2).
 */
public final class RappelSpecifications {

    private RappelSpecifications() {
    }

    public static Specification<Rappel> avecFiltres(
            Long cspsId,
            StatutExecutionRappel statut,
            Long rendezVousId
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (cspsId != null) {
                predicates.add(cb.equal(root.get("cspsId"), cspsId));
            }
            if (statut != null) {
                predicates.add(cb.equal(root.get("statutExecution"), statut));
            }
            if (rendezVousId != null) {
                predicates.add(cb.equal(root.get("rendezVousId"), rendezVousId));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    public static Specification<Rappel> parStatutEtPeriode(
            StatutExecutionRappel statut,
            Long cspsId,
            Instant debut,
            Instant fin
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("statutExecution"), statut));
            ajouterFiltresCommuns(predicates, root, cb, cspsId, debut, fin);
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    /**
     * Compte uniquement les envois réellement réussis (statut ENVOYE) par fournisseur (ENF-21).
     */
    public static Specification<Rappel> parFournisseurEnvoyeEtPeriode(
            FournisseurCommunication fournisseur,
            Long cspsId,
            Instant debut,
            Instant fin
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("fournisseurUtilise"), fournisseur));
            predicates.add(cb.equal(root.get("statutExecution"), StatutExecutionRappel.ENVOYE));
            ajouterFiltresCommuns(predicates, root, cb, cspsId, debut, fin);
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    /**
     * Compte les basculements de secours ayant abouti à un envoi réussi (ENF-21 / ADM-06).
     */
    public static Specification<Rappel> basculementsSecoursEnvoyesEtPeriode(
            Long cspsId,
            Instant debut,
            Instant fin
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isTrue(root.get("basculementSecours")));
            predicates.add(cb.equal(root.get("statutExecution"), StatutExecutionRappel.ENVOYE));
            ajouterFiltresCommuns(predicates, root, cb, cspsId, debut, fin);
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static void ajouterFiltresCommuns(
            List<Predicate> predicates,
            jakarta.persistence.criteria.Root<Rappel> root,
            jakarta.persistence.criteria.CriteriaBuilder cb,
            Long cspsId,
            Instant debut,
            Instant fin
    ) {
        if (cspsId != null) {
            predicates.add(cb.equal(root.get("cspsId"), cspsId));
        }
        if (debut != null) {
            predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), debut));
        }
        if (fin != null) {
            predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), fin));
        }
    }
}
