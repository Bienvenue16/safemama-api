package safemama.admin.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import safemama.admin.dto.CspsRequest;
import safemama.admin.dto.CspsResponse;
import safemama.admin.entity.Csps;
import safemama.admin.mapper.CspsMapper;
import safemama.admin.repository.CspsRepository;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ConflictException;
import safemama.common.exception.ResourceNotFoundException;
import safemama.security.entity.TypeEvenementAcces;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.UtilisateurRepository;
import safemama.security.service.JournalAccesService;

/**
 * Service métier de gestion des centres de santé CSPS (ADM-03).
 */
@Service
@RequiredArgsConstructor
public class CspsService {

    private final CspsRepository cspsRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final JournalAccesService journalAccesService;
    private final CspsMapper cspsMapper;

    @Transactional(readOnly = true)
    public List<CspsResponse> lister(boolean actifsUniquement) {
        List<Csps> centres = actifsUniquement
                ? cspsRepository.findByActifTrueOrderByNomAsc()
                : cspsRepository.findAllByOrderByNomAsc();
        return centres.stream().map(cspsMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public CspsResponse consulter(Long id) {
        return cspsMapper.toResponse(trouverOuErreur(id));
    }

    @Transactional
    public CspsResponse creer(CspsRequest request, Long adminId, String adresseIp) {
        String nom = request.nom().trim();
        String localite = request.localite().trim();

        // Scénario d'erreur ADM-03 : empêcher les doublons nom + localité
        if (cspsRepository.existsByNomIgnoreCaseAndLocaliteIgnoreCase(nom, localite)) {
            throw new ConflictException("Un CSPS portant ce nom existe déjà dans cette localité");
        }

        Csps saved = cspsRepository.saveAndFlush(Csps.builder()
                .nom(nom)
                .localite(localite)
                .actif(true)
                .build());

        tracerActionAdmin(adminId, TypeEvenementAcces.CSPS_CREATED, adresseIp,
                "Création CSPS #" + saved.getId() + " (" + saved.getNom() + " - " + saved.getLocalite() + ")");

        return cspsMapper.toResponse(saved);
    }

    @Transactional
    public CspsResponse modifier(Long id, CspsRequest request, Long adminId, String adresseIp) {
        Csps csps = trouverOuErreur(id);
        String nom = request.nom().trim();
        String localite = request.localite().trim();

        if (cspsRepository.existsByNomIgnoreCaseAndLocaliteIgnoreCaseAndIdNot(nom, localite, id)) {
            throw new ConflictException("Un autre CSPS portant ce nom existe déjà dans cette localité");
        }

        csps.setNom(nom);
        csps.setLocalite(localite);
        Csps updated = cspsRepository.saveAndFlush(csps);

        tracerActionAdmin(adminId, TypeEvenementAcces.CSPS_UPDATED, adresseIp,
                "Modification CSPS #" + updated.getId() + " (" + updated.getNom() + ")");

        return cspsMapper.toResponse(updated);
    }

    @Transactional
    public CspsResponse desactiver(Long id, Long adminId, String adresseIp) {
        Csps csps = trouverOuErreur(id);
        if (!csps.isActif()) {
            throw new BusinessException("Ce CSPS est déjà désactivé");
        }

        csps.setActif(false);
        Csps updated = cspsRepository.save(csps);

        tracerActionAdmin(adminId, TypeEvenementAcces.CSPS_DISABLED, adresseIp,
                "Désactivation CSPS #" + updated.getId() + " (" + updated.getNom() + ")");

        return cspsMapper.toResponse(updated);
    }

    @Transactional
    public CspsResponse reactiver(Long id, Long adminId, String adresseIp) {
        Csps csps = trouverOuErreur(id);
        if (csps.isActif()) {
            throw new BusinessException("Ce CSPS est déjà actif");
        }

        csps.setActif(true);
        Csps updated = cspsRepository.save(csps);

        tracerActionAdmin(adminId, TypeEvenementAcces.CSPS_REACTIVATED, adresseIp,
                "Réactivation CSPS #" + updated.getId() + " (" + updated.getNom() + ")");

        return cspsMapper.toResponse(updated);
    }

    private Csps trouverOuErreur(Long id) {
        return cspsRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("CSPS introuvable (id=" + id + ")"));
    }

    private void tracerActionAdmin(Long adminId, TypeEvenementAcces type, String adresseIp, String details) {
        Utilisateur admin = utilisateurRepository.findById(adminId).orElse(null);
        String identifiant = admin != null ? admin.getNumeroTelephone() : null;
        journalAccesService.enregistrer(admin, identifiant, type, true, adresseIp, details);
    }
}