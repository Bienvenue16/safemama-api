
package safemama.patiente.service;

import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import safemama.Entity.Nourrisson;
import safemama.Entity.Patiente;
import safemama.Repository.NourrissonRepository;
import safemama.Repository.PatienteRepository;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ForbiddenAccessException;
import safemama.common.exception.ResourceNotFoundException;
import safemama.patiente.dto.CreateNourrissonRequest;
import safemama.patiente.dto.NourrissonResponse;
import safemama.security.config.AuthenticatedUser;
import safemama.security.entity.Role;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.UtilisateurRepository;
import safemama.suivi.service.CalendrierPevService;

@Service
@RequiredArgsConstructor
public class NourrissonService {

    private final NourrissonRepository nourrissonRepository;
    private final PatienteRepository patienteRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final CalendrierPevService calendrierPevService;

    @Transactional
    public NourrissonResponse creerNourrisson(
            Long mereId,
            CreateNourrissonRequest request,
            AuthenticatedUser utilisateurConnecte) {

        if (utilisateurConnecte == null
                || utilisateurConnecte.role() != Role.AGENT_SANTE) {
            throw new ForbiddenAccessException(
                    "Seul un agent de santé peut enregistrer un nourrisson."
            );
        }

        Utilisateur agent = utilisateurRepository
                .findWithCspsById(utilisateurConnecte.id())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Agent de santé introuvable.")
                );

        if (!agent.isActif()) {
            throw new ForbiddenAccessException(
                    "Votre compte est désactivé."
            );
        }

        if (agent.getCsps() == null) {
            throw new ForbiddenAccessException(
                    "Votre compte n'est rattaché à aucun CSPS."
            );
        }

        Patiente mere = patienteRepository.findById(mereId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Patiente introuvable.")
                );

        if (mere.getCsps() == null
                || !agent.getCsps().getId().equals(mere.getCsps().getId())) {
            throw new ForbiddenAccessException(
                    "Vous ne pouvez enregistrer un nourrisson que pour une mère de votre CSPS."
            );
        }

        LocalDate aujourdhui = LocalDate.now();

        if (request.dateNaissance().isAfter(aujourdhui)) {
            throw new BusinessException(
                    "La date de naissance ne peut pas être dans le futur."
            );
        }

        if (request.dateNaissance().isBefore(aujourdhui.minusYears(5))) {
            throw new BusinessException(
                    "La date de naissance est trop ancienne : un nourrisson ne peut pas avoir plus de 5 ans."
            );
        }

        Nourrisson nourrisson = Nourrisson.builder()
                .mere(mere)
                .nom(request.nom().trim())
                .sexe(request.sexe())
                .poids(request.poids())
                .dateNaissance(request.dateNaissance())
                .build();

        Nourrisson nourrissonEnregistre =
                nourrissonRepository.save(nourrisson);

        calendrierPevService.genererCalendrier(nourrissonEnregistre);

        return new NourrissonResponse(
                nourrissonEnregistre.getId(),
                mere.getId(),
                nourrissonEnregistre.getNom(),
                nourrissonEnregistre.getSexe(),
                nourrissonEnregistre.getPoids(),
                nourrissonEnregistre.getDateNaissance(),
                nourrissonEnregistre.getCreatedAt()
        );
    }
}
