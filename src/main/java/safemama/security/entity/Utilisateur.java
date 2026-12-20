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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import safemama.admin.entity.Csps;

/**
 * Entité commune représentant tout utilisateur authentifiable de SafeMama.AI
 * (Patiente, Agent de santé, ASC ou Administrateur).
 */
@Entity
@Table(name = "utilisateurs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Utilisateur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false, length = 100)
    private String prenom;

    /**
     * Identifiant de connexion principal, normalisé au format "+226XXXXXXXX".
     */
    @Column(name = "numero_telephone", nullable = false, unique = true, length = 20)
    private String numeroTelephone;

    /**
     * Adresse e-mail optionnelle (notamment pour les agents et administrateurs).
     */
    @Column(unique = true, length = 150)
    private String email;

    /**
     * Empreinte du mot de passe haché avec Argon2id (jamais stocké en clair).
     */
    @Column(name = "mot_de_passe_hash", nullable = false, length = 255)
    private String motDePasseHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Role role;

    /**
     * Fonction métier pour un agent de santé (ex. Sage-femme, Infirmier, Médecin).
     */
    @Column(length = 100)
    private String fonction;

    /**
     * Village de rattachement (indispensable pour restreindre le périmètre d'un ASC).
     */
    @Column(length = 150)
    private String village;

    /**
     * Centre de santé de rattachement (null pour un administrateur global).
     * FetchType.LAZY évite de charger le CSPS inutilement à chaque requête SQL.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "csps_id")
    private Csps csps;

    /**
     * Permet de désactiver un compte sans le supprimer (conservation de l'historique — ADM-02).
     */
    @Builder.Default
    @Column(nullable = false)
    private boolean actif = true;

    /**
     * Indique si l'utilisateur doit changer son mot de passe initial à sa prochaine connexion.
     */
    @Builder.Default
    @Column(name = "doit_changer_mot_de_passe", nullable = false)
    private boolean doitChangerMotDePasse = false;

    /**
     * Version des tokens JWT. Incrémentée à la désactivation, déconnexion ou changement
     * de mot de passe afin d'invalider immédiatement les sessions actives (ENF-12).
     */
    @Builder.Default
    @Column(name = "token_version", nullable = false)
    private long tokenVersion = 0L;

    /**
     * Compteur d'échecs consécutifs de connexion (protection brute-force — AGT-01).
     */
    @Builder.Default
    @Column(name = "tentatives_echec", nullable = false)
    private int tentativesEchec = 0;

    /**
     * Date de fin du verrouillage temporaire après trop de tentatives échouées.
     */
    @Column(name = "bloque_jusqua")
    private Instant bloqueJusqua;

    @Column(name = "derniere_connexion")
    private Instant derniereConnexion;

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

    /**
     * Vérifie si le compte est actuellement verrouillé temporairement.
     */
    public boolean estBloque(Instant now) {
        return this.bloqueJusqua != null && this.bloqueJusqua.isAfter(now);
    }

    /**
     * Invalide immédiatement tous les tokens JWT déjà émis pour cet utilisateur.
     */
    public void revoquerSessions() {
        this.tokenVersion++;
    }
}