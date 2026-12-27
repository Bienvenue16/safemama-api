
package safemama.Entity;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.*;
import lombok.*;
import safemama.security.entity.Utilisateur;
import safemama.suivi.entity.EcheanceSuivi;

@Entity
@Table(name = "consultations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Consultation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dossier_id", nullable = false)
    private DossierSuivi dossier;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "echeance_id")
    private EcheanceSuivi echeance;

    @Column(name = "date_consultation", nullable = false)
    private LocalDate dateConsultation;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_consultation", nullable = false, length = 30)
    private TypeConsultation typeConsultation;

    @Column(name = "observations", length = 2000)
    private String observations;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "professionnel_id", nullable = false)
    private Utilisateur professionnel;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }
}
