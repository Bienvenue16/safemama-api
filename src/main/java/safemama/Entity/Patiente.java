package safemama.Entity;

import java.time.Instant;

import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import safemama.admin.entity.Csps;
import safemama.security.entity.Utilisateur;

/**
 * Femme enceinte ou mère allaitante suivie par un CSPS.
 * La patiente porte sa propre identité car beaucoup de patientes n'auront jamais de compte.
 * Le lien vers Utilisateur est facultatif. Le téléphone n'est pas unique (téléphone partagé).
 */
@Entity
@Table(name = "patientes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Patiente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false, length = 100)
    private String prenom;

    @Column(nullable = false)
    private int age;

    @Column(nullable = false, length = 150)
    private String village;

    @Column(length = 255)
    private String adresse;

    @Enumerated(EnumType.STRING)
    @Column(name = "profil_alphabetisation", nullable = false, length = 20)
    private ProfilAlphabetisation profilAlphabetisation;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut_maternite", nullable = false, length = 20)
    private StatutMaternite statutMaternite;

    @Enumerated(EnumType.STRING)
    @Column(name = "canal_communication_prefere", nullable = false, length = 30)
    private CanalCommunication canalCommunicationPrefere;

    @Enumerated(EnumType.STRING)
    @Column(name = "canal_consultation", nullable = false, length = 30)
    private CanalConsultation canalConsultation;

    /** Numéro normalisé au format "+226XXXXXXXX". */
    @Column(name = "numero_telephone", nullable = false, length = 20)
    private String numeroTelephone;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "csps_id", nullable = false)
    private Csps csps;

    /** Mari ou proche désigné ; supprimé avec la patiente. */
    @OneToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "accompagnant_id", unique = true)
    private Accompagnant accompagnant;

    /** Compte de connexion à l'espace web : null pour une patiente sans compte. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utilisateur_id", unique = true)
    private Utilisateur utilisateur;

    /** Date du consentement recueilli à l'inscription (ENF-48). */
    @Column(name = "consentement_date", nullable = false)
    private Instant consentementDate;

    /** Agent de santé qui a inscrit la patiente et recueilli son consentement. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enrole_par_id", nullable = false)
    private Utilisateur enrolePar;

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
