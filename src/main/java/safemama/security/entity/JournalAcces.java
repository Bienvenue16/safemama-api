package safemama.security.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

/**
 * Entité de traçabilité des connexions et opérations critiques d'administration (ENF-14).
 * Ne doit jamais contenir de mot de passe ni de donnée médicale sensible (BNF-10).
 */
@Entity
@Table(name = "journaux_acces")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JournalAcces {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Utilisateur concerné (peut être null si connexion tentée avec un numéro inexistant).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utilisateur_id")
    private Utilisateur utilisateur;

    /**
     * Identifiant (téléphone normalisé ou brut) utilisé lors d'une tentative d'accès.
     */
    @Column(name = "identifiant_tente", length = 150)
    private String identifiantTente;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_evenement", nullable = false, length = 50)
    private TypeEvenementAcces typeEvenement;

    @Column(nullable = false)
    private boolean succes;

    @Column(name = "adresse_ip", length = 45)
    private String adresseIp;

    @Column(length = 500)
    private String details;

    @Column(name = "date_evenement", nullable = false, updatable = false)
    private Instant dateEvenement;

    @PrePersist
    protected void onCreate() {
        this.dateEvenement = Instant.now();
    }
}