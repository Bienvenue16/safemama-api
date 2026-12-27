package safemama.rendezvous.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "bilans_visite_asc")
public class BilanVisiteAsc {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long rendezVousId;

    @Column(nullable = false)
    private Long ascId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutVisiteAsc statutVisite;

    @Column(length = 1000)
    private String observations;

    @Column(nullable = false)
    private LocalDateTime dateEnregistrement = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getRendezVousId() { return rendezVousId; }
    public void setRendezVousId(Long rendezVousId) { this.rendezVousId = rendezVousId; }
    public Long getAscId() { return ascId; }
    public void setAscId(Long ascId) { this.ascId = ascId; }
    public StatutVisiteAsc getStatutVisite() { return statutVisite; }
    public void setStatutVisite(StatutVisiteAsc statutVisite) { this.statutVisite = statutVisite; }
    public String getObservations() { return observations; }
    public void setObservations(String observations) { this.observations = observations; }
    public LocalDateTime getDateEnregistrement() { return dateEnregistrement; }
}