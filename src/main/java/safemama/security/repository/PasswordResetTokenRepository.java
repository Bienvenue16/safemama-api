package safemama.security.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import safemama.security.entity.PasswordResetToken;

/**
 * Accès aux données pour les jetons de réinitialisation de mot de passe.
 */
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    List<PasswordResetToken> findByUtilisateurId(Long utilisateurId);
}
