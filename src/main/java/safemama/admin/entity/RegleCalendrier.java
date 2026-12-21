package safemama.admin.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import safemama.security.entity.Utilisateur;

/**
 * Paramétrage versionné des règles du calendrier de suivi maternel (ADM-04 / ENF-41).
 * Chaque mise à jour crée une nouvelle version active tout en conservant l'historique des précédentes.
 */
@Entity
@Table(name = "regles_calendrier")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegleCalendrier {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private int version;

    /** Nombre total de Consultations Prénatales prévues (ex. 8 selon l'OMS). */
    @Column(name = "nombre_cpn", nullable = false)
    private int nombreCpn;

    /** Nombre de consultations prénatales clés (ex. 4 au Burkina Faso). */
    @Column(name = "nombre_cpn_cles", nullable = false)
    private int nombreCpnCles;

    /** Intervalle en jours entre deux CPN standard (ex. 45 jours). */
    @Column(name = "intervalle_cpn_jours", nullable = false)
    private int intervalleCpnJours;

    /** Intervalle en jours entre deux CPN clés (ex. 75 jours). */
    @Column(name = "intervalle_cpn_cle_jours", nullable = false)
    private int intervalleCpnCleJours;

    /** Délai de rattrapage dans le même mois (ex. 7 jours = 1 semaine). */
    @Column(name = "delai_rattrapage_meme_mois_jours", nullable = false)
    private int delaiRattrapageMemeMoisJours;

    /** Délai de rattrapage après la fin du mois (ex. 14 jours = 2 semaines). */
    @Column(name = "delai_rattrapage_hors_mois_jours", nullable = false)
    private int delaiRattrapageHorsMoisJours;

    /** Seuil de retard déclenchant une alerte de priorité de relance (ex. 21 jours = 3 semaines). */
    @Column(name = "seuil_alerte_retard_jours", nullable = false)
    private int seuilAlerteRetardJours;

    /** Note ou justification de cette version du protocole sanitaire. */
    @Column(length = 500)
    private String description;

    /** Indique si cette version est celle actuellement utilisée par le moteur de règles. */
    @Builder.Default
    @Column(nullable = false)
    private boolean actif = true;

    /** Administrateur ayant créé cette version (null pour la v1 insérée par Flyway). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "modifie_par_id")
    private Utilisateur modifiePar;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }
}