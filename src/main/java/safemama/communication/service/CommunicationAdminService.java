package safemama.communication.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import safemama.admin.repository.CspsRepository;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ResourceNotFoundException;
import safemama.communication.config.CommunicationProperties;
import safemama.communication.dto.SimulerPanneFournisseurRequest;
import safemama.communication.dto.SuiviCommunicationsAdminResponse;
import safemama.communication.entity.FournisseurCommunication;
import safemama.communication.entity.IncidentFournisseur;
import safemama.communication.entity.StatutExecutionRappel;
import safemama.communication.mapper.RappelMapper;
import safemama.communication.provider.SmsProvider;
import safemama.communication.provider.VoiceCallProvider;
import safemama.communication.repository.IncidentFournisseurRepository;
import safemama.communication.repository.RappelRepository;
import safemama.communication.repository.RappelSpecifications;
import safemama.security.config.AuthenticatedUser;
import safemama.security.entity.TypeEvenementAcces;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.UtilisateurRepository;
import safemama.security.service.JournalAccesService;

/**
 * Service de supervision administrateur des envois SMS/Appels et des pannes fournisseurs (ADM-06 / ENF-19).
 * Ne dépend que des interfaces SmsProvider et VoiceCallProvider (ENF-35).
 */
@Service
public class CommunicationAdminService {

    private final RappelRepository rappelRepository;
    private final IncidentFournisseurRepository incidentRepository;
    private final CspsRepository cspsRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final JournalAccesService journalAccesService;
    private final RappelMapper rappelMapper;
    private final CommunicationProperties properties;
    private final List<SmsProvider> smsProviders;
    private final List<VoiceCallProvider> voiceCallProviders;

    public CommunicationAdminService(
            RappelRepository rappelRepository,
            IncidentFournisseurRepository incidentRepository,
            CspsRepository cspsRepository,
            UtilisateurRepository utilisateurRepository,
            JournalAccesService journalAccesService,
            RappelMapper rappelMapper,
            CommunicationProperties properties,
            List<SmsProvider> smsProviders,
            List<VoiceCallProvider> voiceCallProviders
    ) {
        this.rappelRepository = rappelRepository;
        this.incidentRepository = incidentRepository;
        this.cspsRepository = cspsRepository;
        this.utilisateurRepository = utilisateurRepository;
        this.journalAccesService = journalAccesService;
        this.rappelMapper = rappelMapper;
        this.properties = properties;
        this.smsProviders = smsProviders.stream()
                .sorted(Comparator.comparingInt(SmsProvider::getPriorite))
                .toList();
        this.voiceCallProviders = voiceCallProviders;
    }

    /**
     * Retourne le bilan consolidé des envois (par statut, envois réussis par fournisseur,
     * basculements de secours et incidents en cours).
     */
    @Transactional(readOnly = true)
    public SuiviCommunicationsAdminResponse consulterSuivi(Long cspsId, Instant debut, Instant fin) {
        if (debut != null && fin != null && debut.isAfter(fin)) {
            throw new BusinessException("La date de début doit être antérieure ou égale à la date de fin");
        }
        if (cspsId != null && !cspsRepository.existsById(cspsId)) {
            throw new ResourceNotFoundException("CSPS introuvable : " + cspsId);
        }

        long programmes = rappelRepository.count(RappelSpecifications.parStatutEtPeriode(StatutExecutionRappel.PROGRAMME, cspsId, debut, fin));
        long enCours = rappelRepository.count(RappelSpecifications.parStatutEtPeriode(StatutExecutionRappel.EN_COURS, cspsId, debut, fin));
        long envoyes = rappelRepository.count(RappelSpecifications.parStatutEtPeriode(StatutExecutionRappel.ENVOYE, cspsId, debut, fin));
        long echecs = rappelRepository.count(RappelSpecifications.parStatutEtPeriode(StatutExecutionRappel.ECHEC, cspsId, debut, fin));
        long annules = rappelRepository.count(RappelSpecifications.parStatutEtPeriode(StatutExecutionRappel.ANNULE, cspsId, debut, fin));
        long total = programmes + enCours + envoyes + echecs + annules;

        // ENF-21 : seuls les envois réellement réussis (ENVOYE) sont comptabilisés par fournisseur
        long envoisOrange = rappelRepository.count(RappelSpecifications.parFournisseurEnvoyeEtPeriode(FournisseurCommunication.ORANGE_SMS, cspsId, debut, fin));
        long envoisBbg = rappelRepository.count(RappelSpecifications.parFournisseurEnvoyeEtPeriode(FournisseurCommunication.BBG_SMS, cspsId, debut, fin));
        long envoisPlivo = rappelRepository.count(RappelSpecifications.parFournisseurEnvoyeEtPeriode(FournisseurCommunication.PLIVO_VOICE, cspsId, debut, fin));
        long basculements = rappelRepository.count(RappelSpecifications.basculementsSecoursEnvoyesEtPeriode(cspsId, debut, fin));

        long incidentsNonResolus = incidentRepository.countByResoluFalse();
        List<SuiviCommunicationsAdminResponse.IncidentFournisseurResponse> derniersIncidents = incidentRepository
                .findByOrderByDateIncidentDesc(PageRequest.of(0, 20))
                .stream()
                .map(rappelMapper::toIncidentResponse)
                .toList();

        List<SuiviCommunicationsAdminResponse.StatutFournisseurResponse> fournisseurs = new ArrayList<>();
        for (SmsProvider smsProvider : smsProviders) {
            fournisseurs.add(new SuiviCommunicationsAdminResponse.StatutFournisseurResponse(
                    smsProvider.getFournisseur(),
                    smsProvider.isActif(),
                    smsProvider.isSecours(),
                    incidentRepository.existsByFournisseurPrincipalAndResoluFalse(smsProvider.getFournisseur()),
                    smsProvider.isPanneSimulee()
            ));
        }
        for (VoiceCallProvider voiceProvider : voiceCallProviders) {
            fournisseurs.add(new SuiviCommunicationsAdminResponse.StatutFournisseurResponse(
                    voiceProvider.getFournisseur(),
                    voiceProvider.isActif(),
                    false,
                    incidentRepository.existsByFournisseurPrincipalAndResoluFalse(voiceProvider.getFournisseur()),
                    voiceProvider.isPanneSimulee()
            ));
        }

        return new SuiviCommunicationsAdminResponse(
                properties.isLiveMode() ? "live" : "mock",
                programmes,
                enCours,
                envoyes,
                echecs,
                annules,
                total,
                envoisOrange,
                envoisBbg,
                envoisPlivo,
                basculements,
                incidentsNonResolus,
                incidentsNonResolus > 0,
                fournisseurs,
                derniersIncidents
        );
    }

    /**
     * Marque un incident fournisseur comme résolu par l'administrateur (idempotent et tracé ENF-14).
     */
    @Transactional
    public SuiviCommunicationsAdminResponse.IncidentFournisseurResponse resoudreIncident(
            Long incidentId,
            AuthenticatedUser admin,
            String adresseIp
    ) {
        IncidentFournisseur incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident fournisseur introuvable : " + incidentId));

        if (!incident.isResolu()) {
            incident.setResolu(true);
            incident.setDateResolution(Instant.now());
            incident = incidentRepository.save(incident);

            Utilisateur acteur = admin != null ? utilisateurRepository.findById(admin.id()).orElse(null) : null;
            journalAccesService.enregistrer(
                    acteur,
                    admin != null ? admin.numeroTelephone() : null,
                    TypeEvenementAcces.PROVIDER_INCIDENT_RESOLVED,
                    true,
                    adresseIp,
                    "Résolution de l'incident fournisseur #" + incident.getId()
                            + " (" + incident.getFournisseurPrincipal() + ")"
            );
        }
        return rappelMapper.toIncidentResponse(incident);
    }

    /**
     * Active/désactive une panne simulée sur un fournisseur en mode dev/test (strictement interdit en prod).
     */
    public void configurerSimulationPanne(SimulerPanneFournisseurRequest request) {
        for (SmsProvider provider : smsProviders) {
            if (provider.getFournisseur() == request.fournisseur()) {
                provider.setPanneSimulee(request.panneActive());
                return;
            }
        }
        for (VoiceCallProvider provider : voiceCallProviders) {
            if (provider.getFournisseur() == request.fournisseur()) {
                provider.setPanneSimulee(request.panneActive());
                return;
            }
        }
        throw new BusinessException("Simulation non supportée pour le fournisseur : " + request.fournisseur());
    }
}
