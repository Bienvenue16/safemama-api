package safemama.communication.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Trace persistante des pannes de fournisseurs télécom et des basculements vers le secours
 * (ex. panne Orange SMS -> basculement BBG SMS), visible par l'administrateur (ADM-06 / ENF-19).
 */
@Entity
@Table(name = "incidents_fournisseurs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IncidentFournisseur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "fournisseur_principal", nullable = false, length = 30)
    private FournisseurCommunication fournisseurPrincipal;

    @Enumerated(EnumType.STRING)
    @Column(name = "fournisseur_secours", length = 30)
    private FournisseurCommunication fournisseurSecours;

    @Column(name = "rappel_id")
    private Long rappelId;

    @Builder.Default
    @Column(name = "basculement_reussi", nullable = false)
    private boolean basculementReussi = false;

    @Column(name = "message_erreur", nullable = false, length = 500)
    private String messageErreur;

    @Builder.Default
    @Column(name = "resolu", nullable = false)
    private boolean resolu = false;

    @Column(name = "date_incident", nullable = false, updatable = false)
    private Instant dateIncident;

    @Column(name = "date_resolution")
    private Instant dateResolution;

    @PrePersist
    protected void onCreate() {
        if (this.dateIncident == null) {
            this.dateIncident = Instant.now();
        }
    }
}
