package safemama.communication.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Classe abstraite mère de toutes les communications programmées dans SafeMama.AI
 * (Diagramme de classes : Rappel -> MessageSms / AppelVocal).
 *
 * Utilise la stratégie JPA SINGLE_TABLE : une seule table "rappels" performante pour le
 * planificateur (@Scheduled) et le suivi consolidé (ADM-06), distinguée par la colonne "type_rappel".
 */
@Entity
@Table(name = "rappels")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "type_rappel", discriminatorType = DiscriminatorType.STRING, length = 20)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuperBuilder
public abstract class Rappel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Identifiant du rendez-vous (Module 3), null pour une alerte critique isolée (Module 5). */
    @Column(name = "rendez_vous_id")
    private Long rendezVousId;

    /** Identifiant de la patiente concernée (Module 2). */
    @Column(name = "patiente_id")
    private Long patienteId;

    /** Identifiant du CSPS de rattachement (cloisonnement multi-centres / anti-IDOR). */
    @Column(name = "csps_id")
    private Long cspsId;

    /**
     * Rappel parent dans la chaîne d'exécution :
     * - Un AppelVocal de confirmation référence son MessageSms d'information préalable (AGT-08).
     * - Un AppelVocal d'escalade accompagnant référence l'AppelVocal patiente resté sans réponse (ACC-01).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rappel_parent_id")
    private Rappel rappelParent;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_destinataire", nullable = false, length = 20)
    private TypeDestinataire typeDestinataire;

    @Column(name = "destinataire_nom", length = 150)
    private String destinataireNom;

    /** Numéro normalisé au format "+226XXXXXXXX" via PhoneNumberUtils. */
    @Column(name = "destinataire_telephone", nullable = false, length = 20)
    private String destinataireTelephone;

    /** Date/heure souhaitée d'exécution du rappel. */
    @Column(name = "date_programmation", nullable = false)
    private Instant dateProgrammation;

    /** Date/heure réelle d'envoi au fournisseur télécom. */
    @Column(name = "date_declenchement")
    private Instant dateDeclenchement;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "statut_execution", nullable = false, length = 20)
    private StatutExecutionRappel statutExecution = StatutExecutionRappel.PROGRAMME;

    @Enumerated(EnumType.STRING)
    @Column(name = "fournisseur_utilise", length = 30)
    private FournisseurCommunication fournisseurUtilise;

    /** Indique si l'envoi a basculé sur le fournisseur de secours (ex. Orange SMS -> BBG SMS). */
    @Builder.Default
    @Column(name = "basculement_secours", nullable = false)
    private boolean basculementSecours = false;

    /** Identifiant retourné par la passerelle télécom (utile pour les webhooks Plivo / traçabilité). */
    @Column(name = "reference_externe", length = 120)
    private String referenceExterne;

    @Builder.Default
    @Column(name = "nombre_tentatives", nullable = false)
    private int nombreTentatives = 0;

    @Builder.Default
    @Column(name = "max_tentatives", nullable = false)
    private int maxTentatives = 3;

    /** Prochaine date autorisée pour une nouvelle tentative après échec ou hors plage horaire. */
    @Column(name = "prochaine_tentative")
    private Instant prochaineTentative;

    @Column(name = "derniere_erreur", length = 500)
    private String derniereErreur;

    /** Utilisateur (agent ou admin) ayant programmé le rappel, null si déclenché automatiquement. */
    @Column(name = "cree_par_id")
    private Long creeParId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Retourne le canal concret de ce rappel. */
    public abstract TypeRappel getTypeRappel();

    /** Indique si le rappel dispose encore de tentatives de reprise en cas d'échec. */
    public boolean peutEtreRetente() {
        return this.nombreTentatives < this.maxTentatives;
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.prochaineTentative == null) {
            this.prochaineTentative = this.dateProgrammation;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
