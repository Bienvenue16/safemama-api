
package safemama.suivi.entity;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.*;
import lombok.*;
import safemama.Entity.DossierSuivi;
import safemama.Entity.Nourrisson;

@Entity
@Table(name = "echeances_suivi")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EcheanceSuivi {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dossier_id")
    private DossierSuivi dossier;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "nourrisson_id")
    private Nourrisson nourrisson;

    @Enumerated(EnumType.STRING)
    @Column(name = "categorie", nullable = false, length = 10)
    private CategorieEcheance categorie;

    @Column(name = "code", nullable = false, length = 50)
    private String code;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 20)
    @Builder.Default
    private StatutEcheance statut = StatutEcheance.A_VENIR;

    @Column(name = "date_realisation")
    private LocalDate dateRealisation;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
