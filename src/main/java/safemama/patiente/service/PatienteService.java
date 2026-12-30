
package safemama.patiente.service;

import java.time.Instant;
import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import safemama.Entity.Accompagnant;
import safemama.Entity.Patiente;
import safemama.admin.entity.Csps;
import safemama.admin.repository.CspsRepository;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ForbiddenAccessException;
import safemama.common.exception.ResourceNotFoundException;
import safemama.common.util.PhoneNumberUtils;
import safemama.patiente.dto.CreatePatienteRequest;
import safemama.patiente.dto.PatienteListeResponse;
import safemama.patiente.dto.PatienteResponse;
import safemama.security.config.AuthenticatedUser;
import safemama.security.entity.Role;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.UtilisateurRepository;
import safemama.Repository.ConsultationRepository;
import safemama.Repository.PatienteRepository;
import safemama.Repository.DossierSuiviRepository;

@Service
@RequiredArgsConstructor
public class PatienteService {

    private final PatienteRepository patienteRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final CspsRepository cspsRepository;
    private final DossierSuiviRepository dossierSuiviRepository;
    private final ConsultationRepository consultationRepository;

    /**
     * Enregistre une nouvelle patiente.
     * Seul un agent de santé actif peut effectuer cette opération.
     */
    @Transactional
    public PatienteResponse creerPatiente(
            CreatePatienteRequest request,
            AuthenticatedUser utilisateurConnecte) {

        // 1. Vérifier l'identité et le rôle de l'utilisateur connecté.
        if (utilisateurConnecte == null
                || utilisateurConnecte.id() == null
                || utilisateurConnecte.role() != Role.AGENT_SANTE) {

            throw new ForbiddenAccessException(
                    "Seul un agent de santé peut inscrire une patiente."
            );
        }

        // 2. Récupérer l'utilisateur et son CSPS.
        Utilisateur agent = utilisateurRepository
                .findWithCspsById(utilisateurConnecte.id())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Utilisateur introuvable"
                        )
                );

        // 3. Vérifier que le compte est actif.
        if (!agent.isActif()) {
            throw new ForbiddenAccessException(
                    "Votre compte est désactivé"
            );
        }

        // 4. Vérifier le rôle réel enregistré en base.
        if (agent.getRole() != Role.AGENT_SANTE) {
            throw new ForbiddenAccessException(
                    "Seul un agent de santé peut inscrire une patiente."
            );
        }

        // 5. Vérifier le consentement.
        if (!Boolean.TRUE.equals(request.consentement())) {
            throw new BusinessException(
                    "Le consentement de la patiente est obligatoire"
            );
        }

        // 6. Déterminer le CSPS de rattachement.
        Csps csps = determinerCsps(request, agent);

        // 7. Créer l'accompagnant si les informations sont fournies.
        Accompagnant accompagnant = null;

        if (request.accompagnant() != null) {

            CreatePatienteRequest.AccompagnantRequest donnees =
                    request.accompagnant();

            accompagnant = Accompagnant.builder()
                    .nom(donnees.nom().trim())
                    .prenom(donnees.prenom().trim())
                    .numeroTelephone(
                            PhoneNumberUtils.normalize(
                                    donnees.numeroTelephone()
                            )
                    )
                    .lienDeParente(donnees.lienDeParente())
                    .build();
        }

        // 8. Créer la patiente.
        Patiente patiente = Patiente.builder()
                .nom(request.nom().trim())
                .prenom(request.prenom().trim())
                .age(request.age())
                .village(request.village().trim())
                .adresse(request.adresse())
                .profilAlphabetisation(
                        request.profilAlphabetisation()
                )
                .statutMaternite(request.statutMaternite())
                .canalCommunicationPrefere(
                        request.canalCommunicationPrefere()
                )
                .canalConsultation(request.canalConsultation())
                .numeroTelephone(
                        PhoneNumberUtils.normalize(
                                request.numeroTelephone()
                        )
                )
                .csps(csps)
                .accompagnant(accompagnant)
                .consentementDate(Instant.now())
                .enrolePar(agent)
                .build();

        Patiente patienteEnregistree =
                patienteRepository.save(patiente);

        // 9. Retourner la réponse.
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
     * Détermine le CSPS de rattachement de l'agent de santé.
     */
    private Csps determinerCsps(
            CreatePatienteRequest request,
            Utilisateur agent) {

        if (agent.getCsps() == null) {
            throw new ForbiddenAccessException(
                    "Votre compte n'est rattaché à aucun CSPS"
            );
        }

        Long cspsId = agent.getCsps().getId();

        if (request.cspsId() != null
                && !request.cspsId().equals(cspsId)) {

            throw new ForbiddenAccessException(
                    "Vous ne pouvez pas inscrire une patiente dans un autre CSPS"
            );
        }

        Csps csps = cspsRepository.findById(cspsId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "CSPS introuvable"
                        )
                );

        if (!csps.isActif()) {
            throw new BusinessException(
                    "Ce CSPS est désactivé"
            );
        }

        return csps;
    }

    /**
     * Lister les patientes visibles par l'agent de santé courant (sa CSPS)
     * ou par l'administrateur (tous, ou filtrées par ?cspsId=).
     */
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public java.util.List<PatienteListeResponse> lister(safemama.security.config.AuthenticatedUser utilisateurConnecte, Long cspsId) {
        // Seuls les AGENT_SANTE (CSPS de l'agent) et les ADMIN ont accès à la liste.
        Long restrictCspsId;
        if (utilisateurConnecte.isAdmin()) {
            restrictCspsId = cspsId; // null → toutes
        } else {
            Long agentCspsId = utilisateurConnecte.cspsId();
            if (agentCspsId == null) {
                return java.util.List.of();
            }
            // Seul le CSPS de l'agent est visible.
            restrictCspsId = agentCspsId;
        }

        java.util.List<Patiente> sources = (restrictCspsId == null)
                ? patienteRepository.findAll()
                : patienteRepository.findByCspsId(restrictCspsId);

        java.util.List<PatienteListeResponse> out = new java.util.ArrayList<>();
        for (Patiente p : sources) {
            safemama.Entity.DossierSuivi dossier = dossierSuiviRepository.findByPatienteId(p.getId()).orElse(null);
            java.util.List<safemama.Entity.Consultation> consults = dossier != null
                    ? consultationRepository.findByDossierIdOrderByDateConsultationDesc(dossier.getId())
                    : java.util.List.of();
            LocalDate derniereConsultation = consults.isEmpty()
                    ? null
                    : consults.get(0).getDateConsultation();
            out.add(new PatienteListeResponse(
                    p.getId(),
                    p.getNom(),
                    p.getPrenom(),
                    p.getAge(),
                    p.getVillage(),
                    p.getAdresse(),
                    p.getNumeroTelephone(),
                    p.getProfilAlphabetisation(),
                    p.getStatutMaternite(),
                    p.getCanalCommunicationPrefere(),
                    p.getCanalConsultation(),
                    p.getCsps() != null ? p.getCsps().getId() : null,
                    p.getCsps() != null ? p.getCsps().getNom() : null,
                    p.getConsentementDate(),
                    p.getCreatedAt(),
                    derniereConsultation,
                    consults.size()
            ));
        }
        return out.stream()
                .sorted(java.util.Comparator.comparing(PatienteListeResponse::nom).thenComparing(PatienteListeResponse::prenom))
                .toList();
    }

    /**
     * Consulter une patiente : seuls les agents de santé de sa CSPS et l'administrateur.
     */
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public PatienteResponse consulter(Long id, safemama.security.config.AuthenticatedUser utilisateurConnecte) {
        Patiente patiente = patienteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Patiente introuvable"));

        if (!utilisateurConnecte.isAdmin()) {
            Long agentCspsId = utilisateurConnecte.cspsId();
            if (agentCspsId == null || !patiente.getCsps().getId().equals(agentCspsId)) {
                throw new ResourceNotFoundException("Patiente introuvable");
            }
        }

        return toResponse(patiente);
    }

    private PatienteResponse toResponse(Patiente p) {
        return new PatienteResponse(
                p.getId(),
                p.getNom(),
                p.getPrenom(),
                p.getAge(),
                p.getVillage(),
                p.getAdresse(),
                p.getNumeroTelephone(),
                p.getProfilAlphabetisation(),
                p.getStatutMaternite(),
                p.getCanalCommunicationPrefere(),
                p.getCanalConsultation(),
                p.getCsps().getId(),
                p.getCsps().getNom(),
                p.getConsentementDate(),
                p.getCreatedAt()
        );
    }
}
