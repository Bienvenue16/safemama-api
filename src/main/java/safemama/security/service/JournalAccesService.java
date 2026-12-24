package safemama.security.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import safemama.admin.dto.JournalAccesResponse;
import safemama.security.entity.JournalAcces;
import safemama.security.entity.TypeEvenementAcces;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.JournalAccesRepository;

/**
 * Service de journalisation et de consultation des accès et opérations d'administration (ENF-14).
 * Utilise REQUIRES_NEW pour garantir que les traces d'échec de sécurité sont
 * toujours persistées, même si l'opération appelante échoue et fait un rollback.
 */
@Service
@RequiredArgsConstructor
public class JournalAccesService {

    private final JournalAccesRepository journalAccesRepository;

    /**
     * Enregistre un événement dans le journal des accès (sans jamais y inclure de secret).
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void enregistrer(
            Utilisateur utilisateur,
            String identifiantTente,
            TypeEvenementAcces typeEvenement,
            boolean succes,
            String adresseIp,
            String details
    ) {
        JournalAcces entree = JournalAcces.builder()
                .utilisateur(utilisateur)
                .identifiantTente(tronquer(identifiantTente, 150))
                .typeEvenement(typeEvenement)
                .succes(succes)
                .adresseIp(tronquer(adresseIp, 45))
                .details(tronquer(details, 500))
                .build();

        journalAccesRepository.save(entree);
    }

    private String tronquer(String valeur, int max) {
        if (valeur == null || valeur.length() <= max) {
            return valeur;
        }
        return valeur.substring(0, max);
    }

    /**
     * Consulte le journal des accès de manière paginée (du plus récent au plus ancien).
     */
    @Transactional(readOnly = true)
    public Page<JournalAccesResponse> consulter(Long utilisateurId, Pageable pageable) {
        Page<JournalAcces> page = utilisateurId != null
                ? journalAccesRepository.findByUtilisateurIdOrderByDateEvenementDesc(utilisateurId, pageable)
                : journalAccesRepository.findAllByOrderByDateEvenementDesc(pageable);

        return page.map(entry -> new JournalAccesResponse(
                entry.getId(),
                entry.getUtilisateur() != null ? entry.getUtilisateur().getId() : null,
                entry.getIdentifiantTente(),
                entry.getTypeEvenement(),
                entry.isSucces(),
                entry.getAdresseIp(),
                entry.getDetails(),
                entry.getDateEvenement()
        ));
    }
}