package safemama.admin.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import safemama.admin.dto.RegleCalendrierRequest;
import safemama.admin.dto.RegleCalendrierResponse;
import safemama.admin.entity.RegleCalendrier;
import safemama.admin.mapper.RegleCalendrierMapper;
import safemama.admin.repository.RegleCalendrierRepository;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ResourceNotFoundException;
import safemama.security.entity.TypeEvenementAcces;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.UtilisateurRepository;
import safemama.security.service.JournalAccesService;

/**
 * Service de gestion versionnée des règles du calendrier (ADM-04 / ENF-41 / ENF-74).
 * La méthode consulterRegleActive() est également réutilisable par le Module 2 (moteur de calendrier).
 */
@Service
@RequiredArgsConstructor
public class RegleCalendrierService {

    private final RegleCalendrierRepository regleCalendrierRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final JournalAccesService journalAccesService;
    private final RegleCalendrierMapper regleCalendrierMapper;

    /**
     * Retourne la version actuellement active des règles du calendrier.
     */
    @Transactional(readOnly = true)
    public RegleCalendrierResponse consulterRegleActive() {
        RegleCalendrier active = regleCalendrierRepository.findByActifTrue()
                .orElseThrow(() -> new ResourceNotFoundException("Aucune règle de calendrier active n'est configurée"));
        return regleCalendrierMapper.toResponse(active);
    }

    /**
     * Retourne l'historique complet de toutes les versions (de la plus récente à la v1).
     */
    @Transactional(readOnly = true)
    public List<RegleCalendrierResponse> listerHistorique() {
        return regleCalendrierRepository.findAllByOrderByVersionDesc()
                .stream()
                .map(regleCalendrierMapper::toResponse)
                .toList();
    }

    /**
     * Enregistre une nouvelle version active (v + 1) et désactive la précédente pour conserver l'historique.
     */
    @Transactional
    public RegleCalendrierResponse mettreAJour(RegleCalendrierRequest request, Long adminId, String adresseIp) {
        if (request.nombreCpnCles() > request.nombreCpn()) {
            throw new BusinessException("Le nombre de CPN clés ne peut pas dépasser le nombre total de CPN");
        }

        // Verrouille et désactive l'ancienne version active sans la supprimer (protection concurrence)
        regleCalendrierRepository.findActiveForUpdate().ifPresent(ancienne -> {
            ancienne.setActif(false);
            regleCalendrierRepository.saveAndFlush(ancienne);
        });

        int nouvelleVersion = regleCalendrierRepository.findTopByOrderByVersionDesc()
                .map(r -> r.getVersion() + 1)
                .orElse(1);

        Utilisateur admin = utilisateurRepository.findById(adminId).orElse(null);

        RegleCalendrier nouvelle = regleCalendrierRepository.saveAndFlush(RegleCalendrier.builder()
                .version(nouvelleVersion)
                .nombreCpn(request.nombreCpn())
                .nombreCpnCles(request.nombreCpnCles())
                .intervalleCpnJours(request.intervalleCpnJours())
                .intervalleCpnCleJours(request.intervalleCpnCleJours())
                .delaiRattrapageMemeMoisJours(request.delaiRattrapageMemeMoisJours())
                .delaiRattrapageHorsMoisJours(request.delaiRattrapageHorsMoisJours())
                .seuilAlerteRetardJours(request.seuilAlerteRetardJours())
                .description(request.description() != null ? request.description().trim() : null)
                .actif(true)
                .modifiePar(admin)
                .build());

        String identifiant = admin != null ? admin.getNumeroTelephone() : null;
        journalAccesService.enregistrer(
                admin,
                identifiant,
                TypeEvenementAcces.CALENDAR_RULES_UPDATED,
                true,
                adresseIp,
                "Activation des règles du calendrier version " + nouvelle.getVersion()
        );

        return regleCalendrierMapper.toResponse(nouvelle);
    }
}