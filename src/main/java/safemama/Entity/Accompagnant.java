package safemama.Entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Mari ou proche désigné à l'inscription. Il n'est contacté que si la patiente reste injoignable.
 */
@Entity
@Table(name = "accompagnants")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Accompagnant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false, length = 100)
    private String prenom;

    /** Numéro normalisé au format "+226XXXXXXXX". */
    @Column(name = "numero_telephone", nullable = false, length = 20)
    private String numeroTelephone;

    @Enumerated(EnumType.STRING)
    @Column(name = "lien_de_parente", nullable = false, length = 20)
    private LienDeParente lienDeParente;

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