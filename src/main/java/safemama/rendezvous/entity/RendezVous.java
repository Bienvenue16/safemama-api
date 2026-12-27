package safemama.rendezvous.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "rendez_vous")
public class RendezVous {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long dossierSuiviId;

    @Column(nullable = false)
    private Long cspsId;

    @Column(nullable = false)
    private Long patienteId;

    private Long nourrissonId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TypeRendezVous typeRendezVous;

    private String typeVaccin;

    @Column(nullable = false)
    private LocalDateTime dateHeurePrevue;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutContact statutContact = StatutContact.NON_JOINTE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutConfirmation statutConfirmation = StatutConfirmation.NON_CONFIRMEE;

    private LocalDateTime dateConfirmation;
    private LocalDateTime dateRattrapageProposee;
    private boolean alerteImmunite = false;
    private boolean transmisAsc = false;
    private LocalDateTime dateTransmissionAsc;

    public Long getId() { return id; }
    public Long getDossierSuiviId() { return dossierSuiviId; }
    public void setDossierSuiviId(Long dossierSuiviId) { this.dossierSuiviId = dossierSuiviId; }
    public Long getCspsId() { return cspsId; }
    public void setCspsId(Long cspsId) { this.cspsId = cspsId; }
    public Long getPatienteId() { return patienteId; }
    public void setPatienteId(Long patienteId) { this.patienteId = patienteId; }
    public Long getNourrissonId() { return nourrissonId; }
    public void setNourrissonId(Long nourrissonId) { this.nourrissonId = nourrissonId; }
    public TypeRendezVous getTypeRendezVous() { return typeRendezVous; }
    public void setTypeRendezVous(TypeRendezVous typeRendezVous) { this.typeRendezVous = typeRendezVous; }
    public String getTypeVaccin() { return typeVaccin; }
    public void setTypeVaccin(String typeVaccin) { this.typeVaccin = typeVaccin; }
    public LocalDateTime getDateHeurePrevue() { return dateHeurePrevue; }
    public void setDateHeurePrevue(LocalDateTime dateHeurePrevue) { this.dateHeurePrevue = dateHeurePrevue; }
    public StatutContact getStatutContact() { return statutContact; }
    public void setStatutContact(StatutContact statutContact) { this.statutContact = statutContact; }
    public StatutConfirmation getStatutConfirmation() { return statutConfirmation; }
    public void setStatutConfirmation(StatutConfirmation statutConfirmation) { this.statutConfirmation = statutConfirmation; }
    public LocalDateTime getDateConfirmation() { return dateConfirmation; }
    public void setDateConfirmation(LocalDateTime dateConfirmation) { this.dateConfirmation = dateConfirmation; }
    public LocalDateTime getDateRattrapageProposee() { return dateRattrapageProposee; }
    public void setDateRattrapageProposee(LocalDateTime dateRattrapageProposee) { this.dateRattrapageProposee = dateRattrapageProposee; }
    public boolean isAlerteImmunite() { return alerteImmunite; }
    public void setAlerteImmunite(boolean alerteImmunite) { this.alerteImmunite = alerteImmunite; }
    public boolean isTransmisAsc() { return transmisAsc; }
    public void setTransmisAsc(boolean transmisAsc) { this.transmisAsc = transmisAsc; }
    public LocalDateTime getDateTransmissionAsc() { return dateTransmissionAsc; }
    public void setDateTransmissionAsc(LocalDateTime dateTransmissionAsc) { this.dateTransmissionAsc = dateTransmissionAsc; }
}