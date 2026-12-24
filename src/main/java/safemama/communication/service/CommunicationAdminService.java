package safemama.communication.service;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import safemama.common.exception.BusinessException;
import safemama.common.exception.ResourceNotFoundException;
import safemama.communication.config.CommunicationProperties;
import safemama.communication.dto.SimulerPanneFournisseurRequest;
import safemama.communication.dto.SuiviCommunicationsAdminResponse;
import safemama.communication.entity.FournisseurCommunication;
import safemama.communication.entity.IncidentFournisseur;
import safemama.communication.entity.StatutExecutionRappel;
import safemama.communication.mapper.RappelMapper;
import safemama.communication.provider.BbgSmsProvider;
import safemama.communication.provider.OrangeSmsProvider;
import safemama.communication.provider.PlivoVoiceCallProvider;
import safemama.communication.repository.IncidentFournisseurRepository;
import safemama.communication.repository.RappelRepository;

/**
 * Service de supervision administrateur des envois SMS/Appels et des pannes fournisseurs (ADM-06 / ENF-19).
 */
@Service
public class CommunicationAdminService {

    private final RappelRepository rappelRepository;
    private final IncidentFournisseurRepository incidentRepository;
    private final RappelMapper rappelMapper;
    private final CommunicationProperties properties;
    private final OrangeSmsProvider orangeSmsProvider;
    private final BbgSmsProvider bbgSmsProvider;
    private final PlivoVoiceCallProvider plivoVoiceCallProvider;

    public CommunicationAdminService(
            RappelRepository rappelRepository,
            IncidentFournisseurRepository incidentRepository,
            RappelMapper rappelMapper,
            CommunicationProperties properties,
            OrangeSmsProvider orangeSmsProvider,
            BbgSmsProvider bbgSmsProvider,
            PlivoVoiceCallProvider plivoVoiceCallProvider
    ) {
        this.rappelRepository = rappelRepository;
        this.incidentRepository = incidentRepository;
        this.rappelMapper = rappelMapper;
        this.properties = properties;
        this.orangeSmsProvider = orangeSmsProvider;
        this.bbgSmsProvider = bbgSmsProvider;
        this.plivoVoiceCallProvider = plivoVoiceCallProvider;
    }

    /**
     * Retourne le bilan consolidé des envois (par statut, par fournisseur, basculements de secours et incidents).
     */
    @Transactional(readOnly = true)
    public SuiviCommunicationsAdminResponse consulterSuivi(Long cspsId, Instant debut, Instant fin) {
        if (debut != null && fin != null && debut.isAfter(fin)) {
            throw new BusinessException("La date de début doit être antérieure ou égale à la date de fin");
        }

        long programmes = rappelRepository.countByStatutAndPeriode(StatutExecutionRappel.PROGRAMME, cspsId, debut, fin);
        long enCours = rappelRepository.countByStatutAndPeriode(StatutExecutionRappel.EN_COURS, cspsId, debut, fin);
        long envoyes = rappelRepository.countByStatutAndPeriode(StatutExecutionRappel.ENVOYE, cspsId, debut, fin);
        long echecs = rappelRepository.countByStatutAndPeriode(StatutExecutionRappel.ECHEC, cspsId, debut, fin);
        long annules = rappelRepository.countByStatutAndPeriode(StatutExecutionRappel.ANNULE, cspsId, debut, fin);
        long total = programmes + enCours + envoyes + echecs + annules;

        long envoisOrange = rappelRepository.countByFournisseur(FournisseurCommunication.ORANGE_SMS, cspsId, debut, fin);
        long envoisBbg = rappelRepository.countByFournisseur(FournisseurCommunication.BBG_SMS, cspsId, debut, fin);
        long envoisPlivo = rappelRepository.countByFournisseur(FournisseurCommunication.PLIVO_VOICE, cspsId, debut, fin);
        long basculements = rappelRepository.countBasculementsSecours(cspsId, debut, fin);

        long incidentsNonResolus = incidentRepository.countByResoluFalse();
        List<SuiviCommunicationsAdminResponse.IncidentFournisseurResponse> derniersIncidents = incidentRepository
                .findByOrderByDateIncidentDesc(PageRequest.of(0, 20))
                .stream()
                .map(rappelMapper::toIncidentResponse)
                .toList();

        List<SuiviCommunicationsAdminResponse.StatutFournisseurResponse> fournisseurs = List.of(
                new SuiviCommunicationsAdminResponse.StatutFournisseurResponse(
                        orangeSmsProvider.getFournisseur(),
                        orangeSmsProvider.isActif(),
                        orangeSmsProvider.isSecours(),
                        incidentRepository.existsByFournisseurPrincipalAndResoluFalse(FournisseurCommunication.ORANGE_SMS),
                        orangeSmsProvider.isPanneSimulee()
                ),
                new SuiviCommunicationsAdminResponse.StatutFournisseurResponse(
                        bbgSmsProvider.getFournisseur(),
                        bbgSmsProvider.isActif(),
                        bbgSmsProvider.isSecours(),
                        incidentRepository.existsByFournisseurPrincipalAndResoluFalse(FournisseurCommunication.BBG_SMS),
                        bbgSmsProvider.isPanneSimulee()
                ),
                new SuiviCommunicationsAdminResponse.StatutFournisseurResponse(
                        plivoVoiceCallProvider.getFournisseur(),
                        plivoVoiceCallProvider.isActif(),
                        false,
                        incidentRepository.existsByFournisseurPrincipalAndResoluFalse(FournisseurCommunication.PLIVO_VOICE),
                        plivoVoiceCallProvider.isPanneSimulee()
                )
        );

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
     * Marque un incident fournisseur comme résolu par l'administrateur.
     */
    @Transactional
    public SuiviCommunicationsAdminResponse.IncidentFournisseurResponse resoudreIncident(Long incidentId) {
        IncidentFournisseur incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident fournisseur introuvable : " + incidentId));
        incident.setResolu(true);
        incident.setDateResolution(Instant.now());
        return rappelMapper.toIncidentResponse(incidentRepository.save(incident));
    }

    /**
     * Active/désactive une panne simulée sur un fournisseur en mode dev/test (strictement interdit en prod).
     */
    public void configurerSimulationPanne(SimulerPanneFournisseurRequest request) {
        switch (request.fournisseur()) {
            case ORANGE_SMS -> orangeSmsProvider.setPanneSimulee(request.panneActive());
            case BBG_SMS -> bbgSmsProvider.setPanneSimulee(request.panneActive());
            case PLIVO_VOICE -> plivoVoiceCallProvider.setPanneSimulee(request.panneActive());
            default -> throw new BusinessException(
                    "Simulation non supportée pour le fournisseur : " + request.fournisseur()
            );
        }
    }
}
