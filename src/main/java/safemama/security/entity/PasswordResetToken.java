package safemama.security.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Jeton de réinitialisation de mot de passe.
 *
 * <p>Ne persiste que l'<strong>empreinte SHA-256</strong> du jeton (jamais le jeton brut),
 * afin qu'un accès non autorisé à la base de données ne permet pas la réinitialisation
 * de mot de passe. Le lien/token brut est généré à la demande, transmis au destinataire
 * hors de la base (et non volé), puis invalide immédiatement après usage ou expiration.</p>
 */
@Entity
@Table(name = "password_reset_tokens")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PasswordResetToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utilisateur_id", nullable = false)
    private Utilisateur utilisateur;

    /** Empreinte SHA-256 hexadécimale (64 caractères) du jeton brut généré. */
    @Column(name = "token_hash", nullable = false, length = 64, unique = true)
    private String tokenHash;

    /** Instant à partir duquel le jeton est invalide (30 minutes après génération). */
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    /** Instant d'utilisation effective, nul tant que le jeton n'a pas été consommé. */
    @Column(name = "used_at")
    private Instant usedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    /** True si le jeton a expiré (ou a déjà été utilisé) : le rejouer est refusé. */
    public boolean estExpire() {
        return usedAt != null || expiresAt.isBefore(Instant.now());
    }
}
