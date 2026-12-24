package safemama.security.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import safemama.common.exception.BusinessException;
import safemama.common.exception.ResourceNotFoundException;
import safemama.common.util.PhoneNumberUtils;
import safemama.security.config.SecurityProperties;
import safemama.security.dto.ChangePasswordRequest;
import safemama.security.dto.LoginRequest;
import safemama.security.dto.LoginResponse;
import safemama.security.dto.UserProfileResponse;
import safemama.security.entity.TypeEvenementAcces;
import safemama.security.entity.Utilisateur;
import safemama.security.exception.AccountDisabledException;
import safemama.security.exception.AccountLockedException;
import safemama.security.exception.InvalidCredentialsException;
import safemama.security.mapper.UtilisateurMapper;
import safemama.security.repository.UtilisateurRepository;

/**
 * Service métier d'authentification : connexion, profil courant, déconnexion et changement de mot de passe.
 */
@Service
public class AuthService {

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JournalAccesService journalAccesService;
    private final UtilisateurMapper utilisateurMapper;
    private final SecurityProperties securityProperties;
    /**
     * Empreinte Argon2id factice calculée une seule fois au démarrage afin d'égaliser le temps
     * de réponse lorsqu'un compte est inconnu (protection OWASP contre les Timing Attacks).
     */
    private final String dummyPasswordHash;

    public AuthService(
            UtilisateurRepository utilisateurRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            JournalAccesService journalAccesService,
            UtilisateurMapper utilisateurMapper,
            SecurityProperties securityProperties
    ) {
        this.utilisateurRepository = utilisateurRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.journalAccesService = journalAccesService;
        this.utilisateurMapper = utilisateurMapper;
        this.securityProperties = securityProperties;
        this.dummyPasswordHash = passwordEncoder.encode("safemama-dummy-timing-guard");
    }

    /**
     * Authentifie un utilisateur (téléphone ou e-mail + mot de passe) et retourne un JWT.
     * noRollbackFor garantit que le compteur d'échecs et le verrouillage restent sauvegardés en base
     * même lorsqu'une exception d'authentification est levée.
     */
    @Transactional(noRollbackFor = {
            InvalidCredentialsException.class,
            AccountDisabledException.class,
            AccountLockedException.class
    })
    public LoginResponse login(LoginRequest request, String adresseIp) {
        String rawIdentifiant = request.identifiant().trim();
        Instant now = Instant.now();

        Optional<Utilisateur> optUser = findByPhoneOrEmail(rawIdentifiant);
        if (optUser.isEmpty()) {
            // Vérification factice Argon2id pour empêcher l'énumération de comptes par mesure du temps de réponse
            passwordEncoder.matches(request.motDePasse(), dummyPasswordHash);
            journalAccesService.enregistrer(
                    null, rawIdentifiant, TypeEvenementAcces.LOGIN_FAILURE, false, adresseIp, "Compte introuvable"
            );
            throw new InvalidCredentialsException();
        }

        Utilisateur utilisateur = optUser.orElseThrow(InvalidCredentialsException::new);

        // 1. Compte désactivé par l'administrateur (AGT-01 / ADM-02)
        if (!utilisateur.isActif()) {
            journalAccesService.enregistrer(
                    utilisateur, utilisateur.getNumeroTelephone(), TypeEvenementAcces.LOGIN_FAILURE,
                    false, adresseIp, "Tentative sur compte désactivé"
            );
            throw new AccountDisabledException();
        }

        // 2. Compte temporairement verrouillé (anti-brute-force)
        if (utilisateur.estBloque(now)) {
            journalAccesService.enregistrer(
                    utilisateur, utilisateur.getNumeroTelephone(), TypeEvenementAcces.LOGIN_BLOCKED,
                    false, adresseIp, "Compte temporairement verrouillé"
            );
            throw new AccountLockedException(
                    "Compte temporairement verrouillé suite à trop de tentatives. Réessayez plus tard."
            );
        }

        // 3. Vérification Argon2id du mot de passe
        if (!passwordEncoder.matches(request.motDePasse(), utilisateur.getMotDePasseHash())) {
            handleFailedPasswordAttempt(utilisateur, now, adresseIp);
        }

        // 4. Succès : réinitialisation du compteur et génération du JWT
        utilisateur.setTentativesEchec(0);
        utilisateur.setBloqueJusqua(null);
        utilisateur.setDerniereConnexion(now);
        utilisateurRepository.save(utilisateur);

        String accessToken = jwtService.generateAccessToken(utilisateur);

        journalAccesService.enregistrer(
                utilisateur, utilisateur.getNumeroTelephone(), TypeEvenementAcces.LOGIN_SUCCESS,
                true, adresseIp, "Connexion réussie"
        );

        return new LoginResponse(
                accessToken,
                "Bearer",
                jwtService.getAccessTokenExpirationSeconds(),
                utilisateurMapper.toProfileResponse(utilisateur)
        );
    }

    /**
     * Retourne le profil à jour de l'utilisateur authentifié.
     */
    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentProfile(Long userId) {
        Utilisateur utilisateur = utilisateurRepository.findWithCspsById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));
        return utilisateurMapper.toProfileResponse(utilisateur);
    }

    /**
     * Déconnecte l'utilisateur en révoquant immédiatement ses tokens JWT actifs (ENF-12).
     */
    @Transactional
    public void logout(Long userId, String adresseIp) {
        Utilisateur utilisateur = utilisateurRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));

        utilisateur.revoquerSessions();
        utilisateurRepository.save(utilisateur);

        journalAccesService.enregistrer(
                utilisateur, utilisateur.getNumeroTelephone(), TypeEvenementAcces.LOGOUT,
                true, adresseIp, "Déconnexion et révocation des sessions"
        );
    }

    /**
     * Modifie le mot de passe d'un utilisateur connecté et révoque les anciennes sessions.
     */
    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request, String adresseIp) {
        Utilisateur utilisateur = utilisateurRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));

        if (!passwordEncoder.matches(request.ancienMotDePasse(), utilisateur.getMotDePasseHash())) {
            throw new BusinessException("Le mot de passe actuel est incorrect");
        }
        if (passwordEncoder.matches(request.nouveauMotDePasse(), utilisateur.getMotDePasseHash())) {
            throw new BusinessException("Le nouveau mot de passe doit être différent de l'ancien");
        }

        utilisateur.setMotDePasseHash(passwordEncoder.encode(request.nouveauMotDePasse()));
        utilisateur.setDoitChangerMotDePasse(false);
        utilisateur.revoquerSessions();
        utilisateurRepository.save(utilisateur);

        journalAccesService.enregistrer(
                utilisateur, utilisateur.getNumeroTelephone(), TypeEvenementAcces.PASSWORD_CHANGED,
                true, adresseIp, "Mot de passe modifié"
        );
    }

    private Optional<Utilisateur> findByPhoneOrEmail(String identifiant) {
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

    private void handleFailedPasswordAttempt(Utilisateur utilisateur, Instant now, String adresseIp) {
        int attempts = utilisateur.getTentativesEchec() + 1;
        int maxAttempts = securityProperties.login().maxFailedAttempts();

        if (attempts >= maxAttempts) {
            utilisateur.setTentativesEchec(0);
            utilisateur.setBloqueJusqua(now.plus(
                    securityProperties.login().lockoutDurationMinutes(),
                    ChronoUnit.MINUTES
            ));
            utilisateurRepository.save(utilisateur);

            journalAccesService.enregistrer(
                    utilisateur, utilisateur.getNumeroTelephone(), TypeEvenementAcces.LOGIN_BLOCKED,
                    false, adresseIp, "Verrouillage après " + maxAttempts + " tentatives échouées"
            );
            throw new AccountLockedException(
                    "Compte temporairement verrouillé suite à trop de tentatives. Réessayez plus tard."
            );
        }

        utilisateur.setTentativesEchec(attempts);
        utilisateurRepository.save(utilisateur);

        journalAccesService.enregistrer(
                utilisateur, utilisateur.getNumeroTelephone(), TypeEvenementAcces.LOGIN_FAILURE,
                false, adresseIp, "Mot de passe incorrect (tentative " + attempts + "/" + maxAttempts + ")"
        );
        throw new InvalidCredentialsException();
    }
}