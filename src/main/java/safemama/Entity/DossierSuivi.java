
package safemama.Entity;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "dossiers_suivi")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DossierSuivi {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patiente_id", nullable = false, unique = true)
    private Patiente patiente;

    @Column(name = "date_creation", nullable = false)
    private LocalDate dateCreation;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_date_reference", nullable = false, length = 30)
    private TypeDateReference typeDateReference;

    @Column(name = "date_reference", nullable = false)
    private LocalDate dateReference;

    @Column(name = "date_dernieres_regles")
    private LocalDate dateDernieresRegles;

    @Column(name = "date_prevue_accouchement")
    private LocalDate datePrevueAccouchement;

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
