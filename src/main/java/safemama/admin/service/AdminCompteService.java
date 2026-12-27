package safemama.admin.service;

import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import safemama.admin.dto.CreateCompteRequest;
import safemama.admin.dto.UpdateCompteRequest;
import safemama.admin.entity.Csps;
import safemama.admin.repository.CspsRepository;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ConflictException;
import safemama.common.exception.ResourceNotFoundException;
import safemama.common.util.PhoneNumberUtils;
import safemama.security.dto.UserProfileResponse;
import safemama.security.entity.Role;
import safemama.security.entity.TypeEvenementAcces;
import safemama.security.entity.Utilisateur;
import safemama.security.mapper.UtilisateurMapper;
import safemama.security.repository.UtilisateurRepository;
import safemama.security.service.JournalAccesService;

/**
 * Service d'administration des comptes utilisateurs (ADM-01, ADM-02, ENF-12, ENF-14).
 */
@Service
@RequiredArgsConstructor
public class AdminCompteService {

    private final UtilisateurRepository utilisateurRepository;
    private final CspsRepository cspsRepository;
    private final PasswordEncoder passwordEncoder;
    private final UtilisateurMapper utilisateurMapper;
    private final JournalAccesService journalAccesService;

    @Transactional(readOnly = true)
    public List<UserProfileResponse> lister(Role role, Long cspsId) {
        List<Utilisateur> utilisateurs;
        if (cspsId != null) {
            utilisateurs = utilisateurRepository.findByCspsIdOrderByNomAscPrenomAsc(cspsId);
            if (role != null) {
                utilisateurs = utilisateurs.stream().filter(u -> u.getRole() == role).toList();
            }
        } else if (role != null) {
            utilisateurs = utilisateurRepository.findByRoleOrderByNomAscPrenomAsc(role);
        } else {
            utilisateurs = utilisateurRepository.findAllByOrderByCreatedAtDesc();
        }
        return utilisateurs.stream().map(utilisateurMapper::toProfileResponse).toList();
    }

    @Transactional(readOnly = true)
    public UserProfileResponse consulter(Long id) {
        Utilisateur utilisateur = utilisateurRepository.findWithCspsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Compte introuvable (id=" + id + ")"));
        return utilisateurMapper.toProfileResponse(utilisateur);
    }

    /**
     * Crée un compte (ADM-01) avec hachage Argon2id et contrôle d'unicité téléphone/e-mail.
     */
    @Transactional
    public UserProfileResponse creer(CreateCompteRequest request, Long adminId, String adresseIp) {
        String normalizedPhone = PhoneNumberUtils.normalize(request.numeroTelephone());
        String cleanEmail = normalizeEmail(request.email());

        // Scénario d'erreur ADM-01 : numéro déjà utilisé
        if (utilisateurRepository.existsByNumeroTelephone(normalizedPhone)) {
            throw new ConflictException("Numéro déjà utilisé");
        }
        if (cleanEmail != null && utilisateurRepository.existsByEmailIgnoreCase(cleanEmail)) {
            throw new ConflictException("Adresse e-mail déjà utilisée");
        }

        Csps csps = resolveAndValidateCsps(request.role(), request.cspsId());
        String cleanVillage = cleanOptionalText(request.village());
        if (request.role() == Role.ASC && cleanVillage == null) {
            throw new BusinessException("Le village de rattachement est obligatoire pour un ASC");
        }

        Utilisateur created = utilisateurRepository.saveAndFlush(Utilisateur.builder()
                .nom(request.nom().trim())
                .prenom(request.prenom().trim())
                .numeroTelephone(normalizedPhone)
                .email(cleanEmail)
                .motDePasseHash(passwordEncoder.encode(request.motDePasseInitial()))
                .role(request.role())
                .fonction(cleanOptionalText(request.fonction()))
                .village(cleanVillage)
                .csps(csps)
                .actif(true)
                .doitChangerMotDePasse(true)
                .build());

        tracerActionAdmin(adminId, TypeEvenementAcces.ACCOUNT_CREATED, adresseIp,
                "Création compte #" + created.getId() + " (" + created.getRole() + ")");

        return utilisateurMapper.toProfileResponse(created);
    }

    @Transactional
    public UserProfileResponse modifier(Long id, UpdateCompteRequest request, Long adminId, String adresseIp) {
        Utilisateur utilisateur = utilisateurRepository.findWithCspsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Compte introuvable (id=" + id + ")"));

        String normalizedPhone = PhoneNumberUtils.normalize(request.numeroTelephone());
        String cleanEmail = normalizeEmail(request.email());

        if (utilisateurRepository.existsByNumeroTelephoneAndIdNot(normalizedPhone, id)) {
            throw new ConflictException("Numéro déjà utilisé");
        }
        if (cleanEmail != null && utilisateurRepository.existsByEmailIgnoreCaseAndIdNot(cleanEmail, id)) {
            throw new ConflictException("Adresse e-mail déjà utilisée");
        }

        Csps csps = resolveAndValidateCsps(utilisateur.getRole(), request.cspsId());
        String cleanVillage = cleanOptionalText(request.village());
        if (utilisateur.getRole() == Role.ASC && cleanVillage == null) {
            throw new BusinessException("Le village de rattachement est obligatoire pour un ASC");
        }

        utilisateur.setNom(request.nom().trim());
        utilisateur.setPrenom(request.prenom().trim());
        utilisateur.setNumeroTelephone(normalizedPhone);
        utilisateur.setEmail(cleanEmail);
        utilisateur.setFonction(cleanOptionalText(request.fonction()));
        utilisateur.setVillage(cleanVillage);
        utilisateur.setCsps(csps);

        Utilisateur updated = utilisateurRepository.saveAndFlush(utilisateur);

        tracerActionAdmin(adminId, TypeEvenementAcces.ACCOUNT_UPDATED, adresseIp,
                "Modification compte #" + updated.getId());

        return utilisateurMapper.toProfileResponse(updated);
    }

    /**
     * Désactive un compte sans le supprimer et révoque immédiatement ses sessions JWT (ADM-02 / ENF-12).
     */
    @Transactional
    public UserProfileResponse desactiver(Long id, Long adminId, String adresseIp) {
        if (id.equals(adminId)) {
            throw new BusinessException("Vous ne pouvez pas désactiver votre propre compte");
        }

        Utilisateur utilisateur = utilisateurRepository.findWithCspsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Compte introuvable (id=" + id + ")"));

        // Scénario d'erreur ADM-02 : compte déjà désactivé
        if (!utilisateur.isActif()) {
            throw new BusinessException("Ce compte est déjà désactivé");
        }

        utilisateur.setActif(false);
        utilisateur.revoquerSessions();
        Utilisateur updated = utilisateurRepository.saveAndFlush(utilisateur);

        tracerActionAdmin(adminId, TypeEvenementAcces.ACCOUNT_DISABLED, adresseIp,
                "Désactivation compte #" + updated.getId() + " avec révocation immédiate des sessions");

        return utilisateurMapper.toProfileResponse(updated);
    }

    /**
     * Réactive un compte précédemment désactivé et lève un éventuel verrouillage temporaire.
     */
    @Transactional
    public UserProfileResponse reactiver(Long id, Long adminId, String adresseIp) {
        Utilisateur utilisateur = utilisateurRepository.findWithCspsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Compte introuvable (id=" + id + ")"));

        if (utilisateur.isActif()) {
            throw new BusinessException("Ce compte est déjà actif");
        }

        utilisateur.setActif(true);
        utilisateur.setTentativesEchec(0);
        utilisateur.setBloqueJusqua(null);
        Utilisateur updated = utilisateurRepository.saveAndFlush(utilisateur);

        tracerActionAdmin(adminId, TypeEvenementAcces.ACCOUNT_REACTIVATED, adresseIp,
                "Réactivation compte #" + updated.getId());

        return utilisateurMapper.toProfileResponse(updated);
    }

    private Csps resolveAndValidateCsps(Role role, Long cspsId) {
        boolean cspsObligatoire = (role == Role.AGENT_SANTE || role == Role.ASC);
        if (cspsId == null) {
            if (cspsObligatoire) {
                throw new BusinessException("Un CSPS de rattachement est obligatoire pour le rôle " + role);
            }
            return null;
        }
        Csps csps = cspsRepository.findById(cspsId)
                .orElseThrow(() -> new ResourceNotFoundException("CSPS introuvable (id=" + cspsId + ")"));
        if (!csps.isActif()) {
            throw new BusinessException("Impossible de rattacher un compte à un CSPS désactivé");
        }
        return csps;
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        return email.trim().toLowerCase();
    }

    private String cleanOptionalText(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private void tracerActionAdmin(Long adminId, TypeEvenementAcces type, String adresseIp, String details) {
        Utilisateur admin = utilisateurRepository.findById(adminId).orElse(null);
        String identifiant = admin != null ? admin.getNumeroTelephone() : null;
        journalAccesService.enregistrer(admin, identifiant, type, true, adresseIp, details);
    }
}