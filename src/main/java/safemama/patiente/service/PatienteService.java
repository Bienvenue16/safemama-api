
package safemama.patiente.service;

import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import safemama.Entity.Patiente;

import safemama.patiente.dto.PatienteResponse;
import safemama.Entity.Accompagnant;
import safemama.admin.entity.Csps;
import safemama.admin.repository.CspsRepository;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ForbiddenAccessException;
import safemama.common.exception.ResourceNotFoundException;
import safemama.common.util.PhoneNumberUtils;
import safemama.patiente.dto.CreatePatienteRequest;
import safemama.security.config.AuthenticatedUser;
import safemama.security.entity.Role;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.UtilisateurRepository;
import safemama.Repository.PatienteRepository;

@Service
@RequiredArgsConstructor
public class PatienteService {

    private final PatienteRepository patienteRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final CspsRepository cspsRepository;

    /**
     * Enregistre une nouvelle patiente.
     */
    @Transactional
    public PatienteResponse creerPatiente(
        CreatePatienteRequest request,
        AuthenticatedUser utilisateurConnecte) {

        // 1. Vérifier l'utilisateur connecté
        Utilisateur agent = utilisateurRepository
                .findWithCspsById(utilisateurConnecte.id())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Utilisateur introuvable"));

        if (!agent.isActif()) {
            throw new ForbiddenAccessException(
                    "Votre compte est désactivé");
        }

        // 2. Vérifier le consentement
        if (!Boolean.TRUE.equals(request.consentement())) {
            throw new BusinessException(
                    "Le consentement de la patiente est obligatoire");
        }

        // 3. Déterminer le CSPS de rattachement
        Csps csps = determinerCsps(request, agent);

        // 4. Vérifier le périmètre de l'ASC
        if (agent.getRole() == Role.ASC) {
            if (agent.getVillage() == null
                    || !agent.getVillage().trim()
                            .equalsIgnoreCase(request.village().trim())) {
                throw new ForbiddenAccessException(
                        "Vous ne pouvez inscrire que des patientes de votre village");
            }
        }

        // 5. Créer l'accompagnant si les informations sont fournies
        Accompagnant accompagnant = null;

        if (request.accompagnant() != null) {
            CreatePatienteRequest.AccompagnantRequest donnees =
                    request.accompagnant();

            accompagnant = Accompagnant.builder()
                    .nom(donnees.nom().trim())
                    .prenom(donnees.prenom().trim())
                    .numeroTelephone(
                            PhoneNumberUtils.normalize(donnees.numeroTelephone()))
                    .lienDeParente(donnees.lienDeParente())
                    .build();
        }

        // 6. Créer la patiente
        Patiente patiente = Patiente.builder()
                .nom(request.nom().trim())
                .prenom(request.prenom().trim())
                .age(request.age())
                .village(request.village().trim())
                .adresse(request.adresse())
                .profilAlphabetisation(request.profilAlphabetisation())
                .statutMaternite(request.statutMaternite())
                .canalCommunicationPrefere(
                        request.canalCommunicationPrefere())
                .canalConsultation(request.canalConsultation())
                .numeroTelephone(
                        PhoneNumberUtils.normalize(request.numeroTelephone()))
                .csps(csps)
                .accompagnant(accompagnant)
                .consentementDate(Instant.now())
                .enrolePar(agent)
                .build();

        Patiente patienteEnregistree = patienteRepository.save(patiente);

return new PatienteResponse(
        patienteEnregistree.getId(),
        patienteEnregistree.getNom(),
        patienteEnregistree.getPrenom(),
        patienteEnregistree.getAge(),
        patienteEnregistree.getVillage(),
        patienteEnregistree.getAdresse(),
        patienteEnregistree.getNumeroTelephone(),
        patienteEnregistree.getProfilAlphabetisation(),
        patienteEnregistree.getStatutMaternite(),
        patienteEnregistree.getCanalCommunicationPrefere(),
        patienteEnregistree.getCanalConsultation(),
        patienteEnregistree.getCsps().getId(),
        patienteEnregistree.getCsps().getNom(),
        patienteEnregistree.getConsentementDate(),
        patienteEnregistree.getCreatedAt()
);
    }

    /**
     * Détermine le CSPS selon le rôle de l'utilisateur.
     */
    private Csps determinerCsps(
            CreatePatienteRequest request,
            Utilisateur agent) {

        Long cspsId;

        if (agent.getRole() == Role.ADMIN) {

            if (request.cspsId() == null) {
                throw new BusinessException(
                        "L'administrateur doit sélectionner un CSPS");
            }

            cspsId = request.cspsId();

        } else if (agent.getRole() == Role.AGENT_SANTE
                || agent.getRole() == Role.ASC) {

            if (agent.getCsps() == null) {
                throw new ForbiddenAccessException(
                        "Votre compte n'est rattaché à aucun CSPS");
            }

            cspsId = agent.getCsps().getId();

            if (request.cspsId() != null
                    && !request.cspsId().equals(cspsId)) {
                throw new ForbiddenAccessException(
                        "Vous ne pouvez pas inscrire une patiente dans un autre CSPS");
            }

        } else {
            throw new ForbiddenAccessException(
                    "Vous n'avez pas l'autorisation d'inscrire une patiente");
        }

        Csps csps = cspsRepository.findById(cspsId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("CSPS introuvable"));

        if (!csps.isActif()) {
            throw new BusinessException(
                    "Ce CSPS est désactivé");
        }

        return csps;
    }
}
