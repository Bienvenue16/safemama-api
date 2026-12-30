package safemama.security.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Optional;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import safemama.common.exception.BusinessException;
import safemama.common.util.PhoneNumberUtils;
import safemama.security.entity.PasswordResetToken;
import safemama.security.entity.TypeEvenementAcces;
import safemama.security.entity.Utilisateur;
import safemama.security.exception.AccountDisabledException;
import safemama.security.repository.PasswordResetTokenRepository;
import safemama.security.repository.UtilisateurRepository;

/**
 * Réinitialisation de mot de passe par jeton à usage unique (30 min).
 *
 * <p><strong>Important :</strong> aucun fournisseur d'envoi d'e-mail/SMS n'est configuré.
 * Le jeton généré n'est <em>jamais</em> transmis automatiquement ; seul son empreinte
 * SHA-256 est persistée. La tentative est toujours journalisée. La réponse retournée
 * au client est identique que le compte existe ou non (pas d'énumération de comptes).</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final int TOKEN_EXPIRATION_MINUTES = 30;

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JournalAccesService journalAccesService;

    /**
     * Génère un jeton à usage unique pour l'identifiant donné.
     * Toujours retourné « 200 générique », quelle que soit la validité du compte.
     */
    @Transactional
    public void requestReset(String identifiant, String adresseIp) {
        String rawIdentifiant = identifiant == null ? "" : identifiant.trim();

        Optional<Utilisateur> optUser = findByPhoneOrEmail(rawIdentifiant);
        if (optUser.isEmpty()) {
            // Identifiant inconnu : aucune trace utile déposée, mais déjà journalisé.
            journalAccesService.enregistrer(
                    null, rawIdentifiant, TypeEvenementAcces.PASSWORD_RESET_REQUESTED,
                    false, adresseIp, "Demande de réinitialisation inconnue"
            );
            return;
        }

        Utilisateur utilisateur = optUser.get();

        // Un compte désactivé ne reçoit pas de jeton de réinitialisation : on journalise
        // le refus sans révéler l'existence ou le statut réel du compte au client.
        if (!utilisateur.isActif()) {
            journalAccesService.enregistrer(
                    utilisateur, utilisateur.getNumeroTelephone(), TypeEvenementAcces.PASSWORD_RESET_REQUESTED,
                    false, adresseIp, "Compte désactivé"
            );
            return;
        }

        // Révoque les anciens jetons non utilisés de cet utilisateur (un seul jeton valide actif).
        passwordResetTokenRepository.findByUtilisateurId(utilisateur.getId()).forEach(token -> {
            if (token.getUsedAt() == null && !token.getExpiresAt().isBefore(Instant.now())) {
                token.setUsedAt(Instant.now());
                passwordResetTokenRepository.save(token);
            }
        });

        String tokenBrut = generateToken();
        PasswordResetToken token = PasswordResetToken.builder()
                .utilisateur(utilisateur)
                .tokenHash(hashToken(tokenBrut))
                .expiresAt(Instant.now().plus(TOKEN_EXPIRATION_MINUTES, ChronoUnit.MINUTES))
                .build();
        passwordResetTokenRepository.save(token);

        journalAccesService.enregistrer(
                utilisateur, utilisateur.getNumeroTelephone(), TypeEvenementAcces.PASSWORD_RESET_REQUESTED,
                true, adresseIp,
                "Jeton de réinitialisation enregistré"
        );

        // La transmission n'est PAS automatique : aucun envoi d'e-mail/SMS n'est disponible.
        log.warn("Réinitialisation de mot de passe demandée pour userId={} — aucun fournisseur d'envoi n'est configuré; le jeton n'a PAS été transmis.", utilisateur.getId());
    }

    /**
     * Confirme la réinitialisation via le jeton à usage unique.
     *
     * @return le nouveau mot de passe est appliqué une seule fois, la session est révoquée.
     * @throws BusinessException si le jeton est invalide, expiré ou déjà consommé.
     */
    @Transactional
    public void confirmReset(String tokenBrut, String nouveauMotDePasse, String adresseIp) {
        String tokenBrutNettoyage = tokenBrut == null ? "" : tokenBrut.trim();

        if (tokenBrutNettoyage.isBlank()) {
            throw new BusinessException("Jeton de réinitialisation invalide ou expiré");
        }

        PasswordResetToken token = passwordResetTokenRepository
                .findByTokenHash(hashToken(tokenBrutNettoyage))
                .orElseThrow(() -> new BusinessException("Jeton de réinitialisation invalide ou expiré"));

        Utilisateur utilisateur = token.getUtilisateur();

        if (token.estExpire()) {
            journalAccesService.enregistrer(
                    utilisateur, utilisateur.getNumeroTelephone(), TypeEvenementAcces.PASSWORD_RESET_COMPLETED,
                    false, adresseIp, "Tentative de rejeu de jeton de réinitialisation"
            );
            throw new BusinessException("Jeton de réinitialisation invalide ou expiré");
        }

        if (!utilisateur.isActif()) {
            journalAccesService.enregistrer(
                    utilisateur, utilisateur.getNumeroTelephone(), TypeEvenementAcces.PASSWORD_RESET_COMPLETED,
                    false, adresseIp, "Compte désactivé"
            );
            throw new AccountDisabledException();
        }

        if (passwordEncoder.matches(nouveauMotDePasse, utilisateur.getMotDePasseHash())) {
            throw new BusinessException("Le nouveau mot de passe doit être différent de l'ancien");
        }

        utilisateur.setMotDePasseHash(passwordEncoder.encode(nouveauMotDePasse));
        utilisateur.setDoitChangerMotDePasse(false);
        utilisateur.revoquerSessions();
        utilisateurRepository.save(utilisateur);

        token.setUsedAt(Instant.now());
        passwordResetTokenRepository.save(token);

        // Révoque tout autre jeton non utilisé de cet utilisateur (un seul usage effectif).
        passwordResetTokenRepository.findByUtilisateurId(utilisateur.getId()).forEach(autre -> {
            if (autre.getId() != null && !autre.getId().equals(token.getId()) && autre.getUsedAt() == null) {
                autre.setUsedAt(Instant.now());
                passwordResetTokenRepository.save(autre);
            }
        });

        journalAccesService.enregistrer(
                utilisateur, utilisateur.getNumeroTelephone(), TypeEvenementAcces.PASSWORD_RESET_COMPLETED,
                true, adresseIp, "Mot de passe réinitialisé"
        );
    }

    private Optional<Utilisateur> findByPhoneOrEmail(String identifiant) {
        if (identifiant == null || identifiant.isBlank()) {
            return Optional.empty();
        }
        if (identifiant.contains("@")) {
            return utilisateurRepository.findByEmailIgnoreCase(identifiant);
        }
        try {
            String normalizedPhone = PhoneNumberUtils.normalize(identifiant);
            return utilisateurRepository.findByNumeroTelephone(normalizedPhone);
        } catch (BusinessException ex) {
            return Optional.empty();
        }
    }

    /** Génère un jeton brut d'au moins 256 bits (URL-safe). */
    private String generateToken() {
        SecureRandom random = new SecureRandom();
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Empreinte SHA-256 hexadécimale d'un jeton brut (jamais le jeton en clair). */
    private String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 n'est pas disponible", e);
        }
    }
}
