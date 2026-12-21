package safemama.admin.service;

import java.time.Instant;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import safemama.admin.dto.StatistiquesGeneralesResponse;
import safemama.admin.repository.CspsRepository;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ResourceNotFoundException;
import safemama.security.entity.Role;
import safemama.security.repository.UtilisateurRepository;

/**
 * Calcule les statistiques générales agrégées par CSPS et par période (ADM-05).
 */
@Service
@RequiredArgsConstructor
public class StatistiquesService {

    private final CspsRepository cspsRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final ObjectProvider<StatistiquesRendezVousProvider> rendezVousProvider;

    @Transactional(readOnly = true)
    public StatistiquesGeneralesResponse consulter(Long cspsId, Instant debut, Instant fin) {
        if (debut != null && fin != null && debut.isAfter(fin)) {
            throw new BusinessException("La date de début doit être antérieure ou égale à la date de fin");
        }
        if (cspsId != null && !cspsRepository.existsById(cspsId)) {
            throw new ResourceNotFoundException("CSPS introuvable (id=" + cspsId + ")");
        }

        long cspsActifs = cspsId != null
                ? (cspsRepository.findById(cspsId).filter(c -> c.isActif()).isPresent() ? 1L : 0L)
                : cspsRepository.countByActifTrue();

        long patientes = compterPatientes(cspsId, debut, fin);
        long agentsActifs = cspsId != null
                ? utilisateurRepository.countByRoleAndCspsIdAndActifTrue(Role.AGENT_SANTE, cspsId)
                : utilisateurRepository.countByRoleAndActifTrue(Role.AGENT_SANTE);
        long ascActifs = cspsId != null
                ? utilisateurRepository.countByRoleAndCspsIdAndActifTrue(Role.ASC, cspsId)
                : utilisateurRepository.countByRoleAndActifTrue(Role.ASC);

        // Si le Module 3 n'est pas encore branché, les compteurs affichent proprement 0
        StatistiquesRendezVousProvider rdvStats = rendezVousProvider.getIfAvailable();
        long nombreRendezVous = rdvStats != null ? rdvStats.compterRendezVous(cspsId, debut, fin) : 0L;
        double tauxPresence = rdvStats != null ? rdvStats.calculerTauxPresencePourcent(cspsId, debut, fin) : 0.0;

        return new StatistiquesGeneralesResponse(
                cspsId,
                debut,
                fin,
                cspsActifs,
                patientes,
                agentsActifs,
                ascActifs,
                nombreRendezVous,
                tauxPresence
        );
    }

    private long compterPatientes(Long cspsId, Instant debut, Instant fin) {
        boolean filtrePeriode = (debut != null || fin != null);
        Instant borneDebut = debut != null ? debut : Instant.EPOCH;
        Instant borneFin = fin != null ? fin : Instant.now();

        if (cspsId != null && filtrePeriode) {
            return utilisateurRepository.countByRoleAndCspsIdAndCreatedAtBetween(
                    Role.PATIENTE, cspsId, borneDebut, borneFin
            );
        }
        if (cspsId != null) {
            return utilisateurRepository.countByRoleAndCspsId(Role.PATIENTE, cspsId);
        }
        if (filtrePeriode) {
            return utilisateurRepository.countByRoleAndCreatedAtBetween(
                    Role.PATIENTE, borneDebut, borneFin
            );
        }
        return utilisateurRepository.countByRole(Role.PATIENTE);
    }
}