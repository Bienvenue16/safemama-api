package safemama.communication.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.hibernate.Hibernate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import safemama.admin.entity.Csps;
import safemama.admin.repository.CspsRepository;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ForbiddenAccessException;
import safemama.common.exception.ResourceNotFoundException;
import safemama.common.util.PhoneNumberUtils;
import safemama.communication.config.CommunicationProperties;
import safemama.communication.dto.AlerteCritiqueAppelRequest;
import safemama.communication.dto.ExecutionLotResponse;
import safemama.communication.dto.ProgrammerChaineRappelRequest;
import safemama.communication.dto.ProgrammerChaineRappelResponse;
import safemama.communication.dto.RappelResponse;
import safemama.communication.dto.RetourAppelVocalRequest;
import safemama.communication.entity.AppelVocal;
import safemama.communication.entity.MessageSms;
import safemama.communication.entity.MotifAppel;
import safemama.communication.entity.Rappel;
import safemama.communication.entity.ResultatAppel;
import safemama.communication.entity.StatutExecutionRappel;
import safemama.communication.entity.TypeDestinataire;
import safemama.communication.entity.TypeRappel;
import safemama.communication.exception.ProviderCommunicationException;
import safemama.communication.mapper.RappelMapper;
import safemama.communication.provider.CommunicationGatewayService;
import safemama.communication.provider.ProviderSendResult;
import safemama.communication.repository.RappelRepository;
import safemama.communication.repository.RappelSpecifications;
import safemama.security.config.AuthenticatedUser;
import safemama.security.entity.TypeEvenementAcces;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.UtilisateurRepository;
import safemama.security.service.JournalAccesService;

/**
 * Cœur métier du Module 4 (Communication et rappels) :
 * - Programme les chaînes de rappel (SMS d'information puis appel vocal de confirmation — AGT-08).
 * - Fait respecter les horaires légaux (08h-19h SMS / 09h-18h appels — PAT-03 / PAT-04).
 * - Garantit la confidentialité et la norme GSM-7 / 160 caractères (PAT-03 / PAT-09).
 * - Exécute la file d'attente sous verrou pessimiste (anti-double-envoi), gère les reprises sur échec (ENF-21)
 *   et l'escalade accompagnant (ACC-01).
 * - Reçoit les retours DTMF Plivo de façon idempotente (1 = confirmé, 2 = refusé) et notifie le Module 3.
 * - Déclenche les appels d'urgence sur alerte critique provenant du Module 5.
 */
@Service
public class RappelOrchestratorService implements AlerteCritiqueAppelPort {

    private static final Logger log = LoggerFactory.getLogger(RappelOrchestratorService.class);

    private static final List<StatutExecutionRappel> STATUTS_ELIGIBLES = List.of(
            StatutExecutionRappel.PROGRAMME,
            StatutExecutionRappel.ECHEC
    );

    private final RappelRepository rappelRepository;
    private final CspsRepository cspsRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final SmsContentPolicy smsContentPolicy;
    private final TimeWindowGuard timeWindowGuard;
    private final CommunicationGatewayService gatewayService;
    private final CommunicationProperties properties;
    private final RappelMapper rappelMapper;
    private final Clock communicationClock;
    private final JournalAccesService journalAccesService;
    private final ObjectProvider<RendezVousCommunicationCallback> rendezVousCallbackProvider;
    private final TransactionTemplate isolatedTransactionTemplate;

    public RappelOrchestratorService(
            RappelRepository rappelRepository,
            CspsRepository cspsRepository,
            UtilisateurRepository utilisateurRepository,
            SmsContentPolicy smsContentPolicy,
            TimeWindowGuard timeWindowGuard,
            CommunicationGatewayService gatewayService,
            CommunicationProperties properties,
            RappelMapper rappelMapper,
            Clock communicationClock,
            JournalAccesService journalAccesService,
            ObjectProvider<RendezVousCommunicationCallback> rendezVousCallbackProvider,
            PlatformTransactionManager transactionManager
    ) {
        this.rappelRepository = rappelRepository;
        this.cspsRepository = cspsRepository;
        this.utilisateurRepository = utilisateurRepository;
        this.smsContentPolicy = smsContentPolicy;
        this.timeWindowGuard = timeWindowGuard;
        this.gatewayService = gatewayService;
        this.properties = properties;
        this.rappelMapper = rappelMapper;
        this.communicationClock = communicationClock;
        this.journalAccesService = journalAccesService;
        this.rendezVousCallbackProvider = rendezVousCallbackProvider;
        this.isolatedTransactionTemplate = new TransactionTemplate(transactionManager);
        this.isolatedTransactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * Programme un SMS d'information suivi (par défaut) d'un appel vocal de confirmation (AGT-08).
     * Peut également programmer d'emblée l'appel à l'accompagnant (ACC-01).
     */
    @Transactional
    public ProgrammerChaineRappelResponse programmerChaineRappel(
            ProgrammerChaineRappelRequest request,
            AuthenticatedUser currentUser,
            String adresseIp
    ) {
        if (!currentUser.canAccessCsps(request.cspsId())) {
            throw new ForbiddenAccessException("Vous ne pouvez programmer des rappels que pour votre propre CSPS");
        }
        if (!cspsRepository.existsById(request.cspsId())) {
            throw new ResourceNotFoundException("CSPS introuvable : " + request.cspsId());
        }

        String telPatiente = PhoneNumberUtils.normalize(request.patienteTelephone());
        String telAccompagnant = (request.accompagnantTelephone() != null && !request.accompagnantTelephone().isBlank())
                ? PhoneNumberUtils.normalize(request.accompagnantTelephone())
                : null;
        if (Boolean.TRUE.equals(request.notifierAccompagnantDesLeDepart()) && telAccompagnant == null) {
            throw new BusinessException(
                    "Le numéro de téléphone de l'accompagnant est obligatoire pour le notifier dès le départ"
            );
        }

        // 1. Validation & construction du SMS (confidentialité + GSM-7 + <= 160 caractères)
        String contenuSms = (request.contenuSmsPersonnalise() != null && !request.contenuSmsPersonnalise().isBlank())
                ? smsContentPolicy.validerEtNormaliserSms(request.contenuSmsPersonnalise())
                : smsContentPolicy.construireSmsRendezVous(
                        request.dateRendezVous(),
                        request.heureRendezVous(),
                        request.nomCsps(),
                        request.documentsAApporter()
                );

        int maxTentatives = request.maxTentatives() != null
                ? request.maxTentatives()
                : properties.effectiveMaxAttempts();

        Instant now = communicationClock.instant();
        Instant rawDateSms = request.dateEnvoiSms() != null ? request.dateEnvoiSms() : now;
        Instant dateSmsAjustee = timeWindowGuard.calculerProchainCreneauAutorise(TypeRappel.SMS, null, rawDateSms);

        MessageSms sms = MessageSms.builder()
                .rendezVousId(request.rendezVousId())
                .patienteId(request.patienteId())
                .cspsId(request.cspsId())
                .typeDestinataire(TypeDestinataire.PATIENTE)
                .destinataireNom(request.patienteNom())
                .destinataireTelephone(telPatiente)
                .dateProgrammation(dateSmsAjustee)
                .prochaineTentative(dateSmsAjustee)
                .statutExecution(StatutExecutionRappel.PROGRAMME)
                .maxTentatives(maxTentatives)
                .expediteur(properties.effectiveSenderName())
                .contenu(contenuSms)
                .creeParId(currentUser.id())
                .build();
        sms = rappelRepository.save(sms);

        // 2. Appel vocal de confirmation lié au SMS (le SMS part toujours avant l'appel — AGT-08)
        AppelVocal appelPatiente = null;
        boolean inclureAppel = request.inclureAppelVocal() == null || request.inclureAppelVocal();
        if (inclureAppel) {
            String scriptPatiente = smsContentPolicy.construireScriptAppelPatiente(
                    request.dateRendezVous(),
                    request.heureRendezVous(),
                    request.nomCsps(),
                    request.documentsAApporter()
            );

            Duration delaiApresSms = Duration.ofMinutes(properties.effectiveCallAfterSmsDelayMinutes());
            Instant rawDateAppel = request.dateAppelConfirmation() != null
                    ? request.dateAppelConfirmation()
                    : dateSmsAjustee.plus(delaiApresSms);
            if (rawDateAppel.isBefore(dateSmsAjustee)) {
                rawDateAppel = dateSmsAjustee.plus(delaiApresSms);
            }
            Instant dateAppelAjustee = timeWindowGuard.calculerProchainCreneauAutorise(
                    TypeRappel.APPEL_VOCAL, MotifAppel.CONFIRMATION_RDV, rawDateAppel
            );

            appelPatiente = AppelVocal.builder()
                    .rendezVousId(request.rendezVousId())
                    .patienteId(request.patienteId())
                    .cspsId(request.cspsId())
                    .rappelParent(sms)
                    .typeDestinataire(TypeDestinataire.PATIENTE)
                    .destinataireNom(request.patienteNom())
                    .destinataireTelephone(telPatiente)
                    .dateProgrammation(dateAppelAjustee)
                    .prochaineTentative(dateAppelAjustee)
                    .statutExecution(StatutExecutionRappel.PROGRAMME)
                    .maxTentatives(maxTentatives)
                    .motifAppel(MotifAppel.CONFIRMATION_RDV)
                    .scriptVocal(scriptPatiente)
                    .resultatAppel(ResultatAppel.EN_ATTENTE)
                    .accompagnantNom(request.accompagnantNom())
                    .accompagnantTelephone(telAccompagnant)
                    .escaladeEffectuee(Boolean.FALSE)
                    .creeParId(currentUser.id())
                    .build();
            appelPatiente = rappelRepository.save(appelPatiente);
        }

        // 3. Option ACC-01 : appel d'information direct vers l'accompagnant dès le départ
        AppelVocal appelAccompagnant = null;
        if (Boolean.TRUE.equals(request.notifierAccompagnantDesLeDepart())) {
            String scriptAccompagnant = smsContentPolicy.construireScriptAppelAccompagnant(
                    request.dateRendezVous(),
                    request.heureRendezVous(),
                    request.nomCsps(),
                    request.documentsAApporter()
            );
            Instant dateAppelAcc = timeWindowGuard.calculerProchainCreneauAutorise(
                    TypeRappel.APPEL_VOCAL,
                    MotifAppel.RELANCE_ACCOMPAGNANT,
                    dateSmsAjustee.plus(Duration.ofMinutes(properties.effectiveCallAfterSmsDelayMinutes()))
            );
            appelAccompagnant = AppelVocal.builder()
                    .rendezVousId(request.rendezVousId())
                    .patienteId(request.patienteId())
                    .cspsId(request.cspsId())
                    .rappelParent(sms)
                    .typeDestinataire(TypeDestinataire.ACCOMPAGNANT)
                    .destinataireNom(request.accompagnantNom())
                    .destinataireTelephone(telAccompagnant)
                    .dateProgrammation(dateAppelAcc)
                    .prochaineTentative(dateAppelAcc)
                    .statutExecution(StatutExecutionRappel.PROGRAMME)
                    .maxTentatives(maxTentatives)
                    .motifAppel(MotifAppel.RELANCE_ACCOMPAGNANT)
                    .scriptVocal(scriptAccompagnant)
                    .resultatAppel(ResultatAppel.EN_ATTENTE)
                    .escaladeEffectuee(Boolean.FALSE)
                    .creeParId(currentUser.id())
                    .build();
            appelAccompagnant = rappelRepository.save(appelAccompagnant);
        }

        Utilisateur acteur = utilisateurRepository.findById(currentUser.id()).orElse(null);
        journalAccesService.enregistrer(
                acteur,
                currentUser.numeroTelephone(),
                TypeEvenementAcces.COMMUNICATION_PROGRAMMED,
                true,
                adresseIp,
                "Chaîne de rappel programmée pour RDV #" + request.rendezVousId() + " (SMS #" + sms.getId() + ")"
        );

        return new ProgrammerChaineRappelResponse(
                rappelMapper.toResponse(sms),
                rappelMapper.toResponse(appelPatiente),
                rappelMapper.toResponse(appelAccompagnant)
        );
    }

    /**
     * Port d'entrée du Module 5 (Chatbot) : déclenche un appel vocal sur alerte médicale critique.
     * Le script ne contient jamais de symptôme ni de diagnostic (PAT-09 Scénario 2).
     */
    @Override
    @Transactional
    public RappelResponse declencherAppelAlerteCritique(AlerteCritiqueAppelRequest request) {
        return declencherAppelAlerteCritique(request, null, null);
    }

    /**
     * Déclenchement d'appel d'alerte critique depuis un endpoint REST authentifié (avec contrôle CSPS).
     */
    @Transactional
    public RappelResponse declencherAppelAlerteCritique(
            AlerteCritiqueAppelRequest request,
            AuthenticatedUser currentUser,
            String adresseIp
    ) {
        Long cspsId = request.cspsId();
        if (currentUser != null && !currentUser.isAdmin()) {
            if (cspsId == null) {
                // Rattache automatiquement l'alerte au CSPS de l'agent connecté
                cspsId = currentUser.cspsId();
            } else if (!currentUser.canAccessCsps(cspsId)) {
                throw new ForbiddenAccessException("Accès refusé aux alertes d'un autre CSPS");
            }
        }

        final Long cspsIdFinal = cspsId;
        String nomCspsEffectif = request.nomCsps();
        if (cspsIdFinal != null) {
            Csps csps = cspsRepository.findById(cspsIdFinal)
                    .orElseThrow(() -> new ResourceNotFoundException("CSPS introuvable : " + cspsIdFinal));
            if (nomCspsEffectif == null || nomCspsEffectif.isBlank()) {
                nomCspsEffectif = csps.getNom();
            }
        }

        String telPatiente = PhoneNumberUtils.normalize(request.patienteTelephone());
        String telAccompagnant = (request.accompagnantTelephone() != null && !request.accompagnantTelephone().isBlank())
                ? PhoneNumberUtils.normalize(request.accompagnantTelephone())
                : null;

        String scriptCritique = smsContentPolicy.construireScriptAlerteCritique(nomCspsEffectif);
        Instant now = communicationClock.instant();
        Instant dateAppel = timeWindowGuard.calculerProchainCreneauAutorise(
                TypeRappel.APPEL_VOCAL, MotifAppel.ALERTE_CRITIQUE, now
        );

        AppelVocal appel = AppelVocal.builder()
                .patienteId(request.patienteId())
                .cspsId(cspsId)
                .typeDestinataire(TypeDestinataire.PATIENTE)
                .destinataireNom(request.patienteNom())
                .destinataireTelephone(telPatiente)
                .dateProgrammation(dateAppel)
                .prochaineTentative(dateAppel)
                .statutExecution(StatutExecutionRappel.PROGRAMME)
                .maxTentatives(properties.effectiveMaxAttempts())
                .motifAppel(MotifAppel.ALERTE_CRITIQUE)
                .scriptVocal(scriptCritique)
                .resultatAppel(ResultatAppel.EN_ATTENTE)
                .accompagnantNom(request.accompagnantNom())
                .accompagnantTelephone(telAccompagnant)
                .escaladeEffectuee(Boolean.FALSE)
                .creeParId(currentUser != null ? currentUser.id() : null)
                .build();
        appel = rappelRepository.save(appel);

        boolean immediat = request.executerImmediatement() == null || request.executerImmediatement();
        if (immediat && timeWindowGuard.estDansPlageAutorisee(TypeRappel.APPEL_VOCAL, MotifAppel.ALERTE_CRITIQUE, now)) {
            executerUnRappel(appel, now);
        }

        Utilisateur acteur = currentUser != null ? utilisateurRepository.findById(currentUser.id()).orElse(null) : null;
        String identifiant = currentUser != null ? currentUser.numeroTelephone() : "MODULE5_CHATBOT";
        journalAccesService.enregistrer(
                acteur,
                identifiant,
                TypeEvenementAcces.CRITICAL_ALERT_CALL_TRIGGERED,
                appel.getStatutExecution() == StatutExecutionRappel.ENVOYE,
                adresseIp,
                "Appel alerte critique #" + appel.getId() + " pour patiente #" + request.patienteId()
        );

        return rappelMapper.toResponse(appel);
    }

    /**
     * Exécution globale de la file éligible (utilisée par le planificateur @Scheduled).
     * Volontairement non-@Transactional au niveau du lot : chaque rappel s'exécute dans sa propre
     * transaction isolée (REQUIRES_NEW + verrou FOR UPDATE) afin qu'un échec inattendu sur un rappel
     * ne provoque jamais le rollback (ni le double envoi) des rappels déjà transmis.
     */
    public ExecutionLotResponse executerRappelsEligibles() {
        return executerRappelsEligiblesPourCsps(null);
    }

    /**
     * Exécution manuelle déclenchée par l'API : globale pour ADMIN, strictement limitée à son CSPS pour AGENT_SANTE.
     */
    public ExecutionLotResponse executerRappelsEligibles(AuthenticatedUser currentUser) {
        if (currentUser.isAdmin()) {
            return executerRappelsEligiblesPourCsps(null);
        }
        if (currentUser.cspsId() == null) {
            throw new ForbiddenAccessException("Aucun CSPS rattaché à votre compte");
        }
        return executerRappelsEligiblesPourCsps(currentUser.cspsId());
    }

    private enum ResultatTraitementUnitaire {
        IGNORE,
        ENVOYE,
        ECHEC,
        REPORTE_HORS_PLAGE,
        EN_ATTENTE_PARENT,
        ANNULE_PAR_PARENT
    }

    private ExecutionLotResponse executerRappelsEligiblesPourCsps(Long cspsId) {
        Instant now = communicationClock.instant();
        int batchSize = properties.scheduler() != null ? properties.scheduler().effectiveBatchSize() : 50;
        PageRequest limit = PageRequest.of(0, batchSize);

        List<Long> eligibleIds = (cspsId == null)
                ? rappelRepository.findEligibleIds(STATUTS_ELIGIBLES, now, limit)
                : rappelRepository.findEligibleIdsForCsps(cspsId, STATUTS_ELIGIBLES, now, limit);

        int traites = 0;
        int envoyes = 0;
        int echoues = 0;
        int reportesHorsPlage = 0;
        int enAttenteParent = 0;

        for (Long id : eligibleIds) {
            try {
                ResultatTraitementUnitaire resultat = isolatedTransactionTemplate.execute(
                        status -> traiterRappelDansTransactionIsolee(id, now)
                );
                if (resultat == null || resultat == ResultatTraitementUnitaire.IGNORE) {
                    continue;
                }
                traites++;
                switch (resultat) {
                    case ENVOYE -> envoyes++;
                    case ECHEC -> echoues++;
                    case REPORTE_HORS_PLAGE -> reportesHorsPlage++;
                    case EN_ATTENTE_PARENT -> enAttenteParent++;
                    case ANNULE_PAR_PARENT, IGNORE -> { }
                }
            } catch (RuntimeException ex) {
                // Isole une panne inattendue sur un rappel sans annuler les autres rappels déjà committés
                log.error("Erreur inattendue lors du traitement isolé du rappel #{}", id, ex);
                traites++;
                echoues++;
            }
        }

        return new ExecutionLotResponse(traites, envoyes, echoues, reportesHorsPlage, enAttenteParent);
    }

    private ResultatTraitementUnitaire traiterRappelDansTransactionIsolee(Long id, Instant now) {
        // Verrou pessimiste ligne par ligne (compatible PostgreSQL FOR UPDATE) : évite les doubles envois
        Rappel rappel = rappelRepository.findByIdForUpdate(id).orElse(null);
        if (rappel == null || !estEncoreEligible(rappel, now)) {
            return ResultatTraitementUnitaire.IGNORE;
        }
        rappel = (Rappel) Hibernate.unproxy(rappel);

        // Règle 1 : un appel vocal lié à un SMS ne part jamais avant que le SMS ne soit ENVOYE (AGT-08)
        // Hibernate.unproxy garantit la résolution exacte de la sous-classe même derrière un proxy LAZY.
        Rappel parent = rappel.getRappelParent() != null ? (Rappel) Hibernate.unproxy(rappel.getRappelParent()) : null;
        if (parent instanceof MessageSms parentSms) {
            if (parentSms.getStatutExecution() == StatutExecutionRappel.ANNULE) {
                rappel.setStatutExecution(StatutExecutionRappel.ANNULE);
                rappel.setProchaineTentative(null);
                rappelRepository.save(rappel);
                return ResultatTraitementUnitaire.ANNULE_PAR_PARENT;
            }
            if (parentSms.getStatutExecution() != StatutExecutionRappel.ENVOYE) {
                if (parentSms.getStatutExecution() == StatutExecutionRappel.ECHEC && !parentSms.peutEtreRetente()) {
                    rappel.setDerniereErreur("En attente : le SMS d'information préalable a échoué définitivement");
                    rappelRepository.save(rappel);
                }
                return ResultatTraitementUnitaire.EN_ATTENTE_PARENT;
            }
        }

        // Règle 2 : vérification temps réel de la plage horaire (08h-19h SMS / 09h-18h Appels)
        MotifAppel motif = (rappel instanceof AppelVocal av) ? av.getMotifAppel() : null;
        if (!timeWindowGuard.estDansPlageAutorisee(rappel.getTypeRappel(), motif, now)) {
            Instant prochainCreneau = timeWindowGuard.calculerProchainCreneauAutorise(
                    rappel.getTypeRappel(), motif, now
            );
            rappel.setProchaineTentative(prochainCreneau);
            rappelRepository.save(rappel);
            return ResultatTraitementUnitaire.REPORTE_HORS_PLAGE;
        }

        return executerUnRappel(rappel, now)
                ? ResultatTraitementUnitaire.ENVOYE
                : ResultatTraitementUnitaire.ECHEC;
    }

    /**
     * Relance manuellement un rappel en échec ou programmé (sous verrou pessimiste et contrôle CSPS).
     */
    @Transactional
    public RappelResponse relancerRappel(Long rappelId, AuthenticatedUser currentUser) {
        Rappel rappel = chargerRappelPourModification(rappelId, currentUser);
        if (rappel.getStatutExecution() == StatutExecutionRappel.ENVOYE) {
            throw new BusinessException("Ce rappel a déjà été envoyé avec succès");
        }
        if (rappel.getStatutExecution() == StatutExecutionRappel.ANNULE) {
            throw new BusinessException("Impossible de relancer un rappel annulé");
        }

        Rappel parent = rappel.getRappelParent() != null ? (Rappel) Hibernate.unproxy(rappel.getRappelParent()) : null;
        if (parent instanceof MessageSms parentSms
                && parentSms.getStatutExecution() != StatutExecutionRappel.ENVOYE) {
            throw new BusinessException(
                    "Le SMS d'information préalable (#" + parentSms.getId()
                            + ") doit être envoyé avant de déclencher l'appel vocal"
            );
        }

        Instant now = communicationClock.instant();
        MotifAppel motif = (rappel instanceof AppelVocal av) ? av.getMotifAppel() : null;
        if (!timeWindowGuard.estDansPlageAutorisee(rappel.getTypeRappel(), motif, now)) {
            Instant prochainCreneau = timeWindowGuard.calculerProchainCreneauAutorise(
                    rappel.getTypeRappel(), motif, now
            );
            rappel.setProchaineTentative(prochainCreneau);
            rappelRepository.save(rappel);
            throw new BusinessException(
                    "Envoi refusé hors plage horaire autorisée (prochain créneau : " + prochainCreneau + ")"
            );
        }

        // Si les tentatives étaient épuisées, une relance manuelle accorde 1 tentative supplémentaire
        if (!rappel.peutEtreRetente()) {
            rappel.setMaxTentatives(rappel.getNombreTentatives() + 1);
        }

        executerUnRappel(rappel, now);
        return rappelMapper.toResponse(rappel);
    }

    /**
     * Enregistre le retour d'un appel vocal (touche DTMF "1" ou "2", ou non-réponse) par ID interne.
     */
    @Transactional
    public RappelResponse traiterRetourAppelParId(
            Long rappelId,
            RetourAppelVocalRequest request,
            AuthenticatedUser currentUser
    ) {
        Rappel rappel = chargerRappelPourModification(rappelId, currentUser);
        return traiterRetourAppel(rappel, request);
    }

    /**
     * Point d'entrée webhook Plivo : verrouille et met à jour l'appel via sa référence externe (request_uuid).
     */
    @Transactional
    public RappelResponse traiterWebhookPlivo(RetourAppelVocalRequest request) {
        if (request.referenceExterne() == null || request.referenceExterne().isBlank()) {
            throw new BusinessException("La référence externe Plivo est obligatoire");
        }
        Rappel rappel = rappelRepository.findByReferenceExterneForUpdate(request.referenceExterne().trim())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Appel introuvable pour la référence externe : " + request.referenceExterne()
                ));
        return traiterRetourAppel(rappel, request);
    }

    /**
     * Annule les rappels non encore envoyés d'un rendez-vous (ex. patiente déjà confirmée en ligne — PAT-05).
     */
    @Transactional
    public int annulerRappelsRendezVous(Long rendezVousId, AuthenticatedUser currentUser) {
        List<Rappel> rappels = rappelRepository.findByRendezVousIdOrderByDateProgrammationAsc(rendezVousId);
        int annules = 0;
        for (Rappel rappel : rappels) {
            if (currentUser != null && !currentUser.isAdmin() && !currentUser.canAccessCsps(rappel.getCspsId())) {
                throw new ForbiddenAccessException("Accès refusé aux rappels d'un autre CSPS");
            }
            if (rappel.getStatutExecution() == StatutExecutionRappel.PROGRAMME
                    || rappel.getStatutExecution() == StatutExecutionRappel.ECHEC) {
                rappel.setStatutExecution(StatutExecutionRappel.ANNULE);
                rappel.setProchaineTentative(null);
                rappelRepository.save(rappel);
                annules++;
            }
        }
        return annules;
    }

    @Transactional(readOnly = true)
    public Page<RappelResponse> rechercher(
            Long cspsId,
            StatutExecutionRappel statut,
            Long rendezVousId,
            Pageable pageable,
            AuthenticatedUser currentUser
    ) {
        Long cspsFiltre = determinerCspsFiltre(cspsId, currentUser);
        Pageable sortedPageable = PageRequest.of(
                pageable.getPageNumber(),
                pageable.getPageSize(),
                Sort.by(Sort.Order.desc("dateProgrammation"), Sort.Order.desc("id"))
        );
        return rappelRepository.findAll(
                        RappelSpecifications.avecFiltres(cspsFiltre, statut, rendezVousId),
                        sortedPageable
                )
                .map(rappelMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public RappelResponse consulter(Long rappelId, AuthenticatedUser currentUser) {
        return rappelMapper.toResponse(chargerRappelAvecControleCsps(rappelId, currentUser));
    }

    private RappelResponse traiterRetourAppel(Rappel rappel, RetourAppelVocalRequest request) {
        Rappel concrete = (Rappel) Hibernate.unproxy(rappel);
        if (!(concrete instanceof AppelVocal appel)) {
            throw new BusinessException("Un retour vocal/DTMF ne s'applique qu'à un AppelVocal");
        }
        if (appel.getStatutExecution() == StatutExecutionRappel.ANNULE) {
            throw new BusinessException("Impossible d'enregistrer un retour sur un appel annulé");
        }
        if (appel.getNombreTentatives() == 0) {
            throw new BusinessException("Impossible d'enregistrer un retour avant qu'une tentative d'appel n'ait été lancée");
        }

        Instant now = communicationClock.instant();
        String touche = request.toucheDtmf() != null ? request.toucheDtmf().trim() : "";
        if (touche.isEmpty() && request.repondu() == null) {
            throw new BusinessException(
                    "Indiquez soit toucheDtmf ('1' pour confirmer, '2' pour refuser), soit repondu (true/false)"
            );
        }

        if ("1".equals(touche)) {
            // Idempotence webhook Plivo : ne pas re-notifier le Module 3 en cas de doublon réseau
            if (appel.getResultatAppel() == ResultatAppel.CONFIRME) {
                return rappelMapper.toResponse(appel);
            }
            if (appel.getResultatAppel() == ResultatAppel.REFUSE) {
                throw new BusinessException("Cet appel a déjà reçu une réponse définitive (REFUSE)");
            }
            appel.setToucheDtmf("1");
            appel.setResultatAppel(ResultatAppel.CONFIRME);
            appel.setStatutExecution(StatutExecutionRappel.ENVOYE);
            appel.setDerniereErreur(null);
            appel.setProchaineTentative(null);
            rappelRepository.save(appel);

            Long rdvId = appel.getRendezVousId();
            if (rdvId != null) {
                rendezVousCallbackProvider.ifAvailable(cb -> cb.onPresenceConfirmee(rdvId));
            }
            return rappelMapper.toResponse(appel);
        }

        if ("2".equals(touche)) {
            if (appel.getResultatAppel() == ResultatAppel.REFUSE) {
                return rappelMapper.toResponse(appel);
            }
            if (appel.getResultatAppel() == ResultatAppel.CONFIRME) {
                throw new BusinessException("Cet appel a déjà reçu une réponse définitive (CONFIRME)");
            }
            appel.setToucheDtmf("2");
            appel.setResultatAppel(ResultatAppel.REFUSE);
            appel.setStatutExecution(StatutExecutionRappel.ENVOYE);
            appel.setDerniereErreur(null);
            appel.setProchaineTentative(null);
            rappelRepository.save(appel);

            Long rdvId = appel.getRendezVousId();
            if (rdvId != null) {
                rendezVousCallbackProvider.ifAvailable(cb -> cb.onPresenceRefusee(rdvId));
            }
            return rappelMapper.toResponse(appel);
        }

        if (!touche.isEmpty()) {
            throw new BusinessException("Touche DTMF invalide : '" + touche + "' (attendu : '1' ou '2')");
        }

        if (appel.getResultatAppel() == ResultatAppel.CONFIRME
                || appel.getResultatAppel() == ResultatAppel.REFUSE) {
            throw new BusinessException("Cet appel a déjà reçu une réponse définitive (" + appel.getResultatAppel() + ")");
        }

        // Pas de touche DTMF : soit l'accompagnant/alerte a décroché, soit appel non répondu
        if (Boolean.TRUE.equals(request.repondu()) && appel.getMotifAppel() != MotifAppel.CONFIRMATION_RDV) {
            appel.setResultatAppel(ResultatAppel.ACCOMPAGNANT_INFORME);
            appel.setStatutExecution(StatutExecutionRappel.ENVOYE);
            appel.setProchaineTentative(null);
            rappelRepository.save(appel);
            return rappelMapper.toResponse(appel);
        }

        // Absence de réponse -> tentative suivante ou passage en NON_JOINTE + escalade accompagnant
        appel.setResultatAppel(ResultatAppel.NON_REPONDU);
        if (appel.peutEtreRetente()) {
            Instant prochaine = timeWindowGuard.calculerProchainCreneauAutorise(
                    TypeRappel.APPEL_VOCAL,
                    appel.getMotifAppel(),
                    now.plus(Duration.ofMinutes(properties.effectiveRetryDelayMinutes()))
            );
            appel.setStatutExecution(StatutExecutionRappel.PROGRAMME);
            appel.setProchaineTentative(prochaine);
            appel.setDerniereErreur("Appel non répondu (tentative " + appel.getNombreTentatives()
                    + "/" + appel.getMaxTentatives() + "), reprise planifiée");
            rappelRepository.save(appel);
        } else {
            appel.setStatutExecution(StatutExecutionRappel.ECHEC);
            appel.setProchaineTentative(null);
            appel.setDerniereErreur("Patiente non jointe après " + appel.getNombreTentatives() + " tentative(s)");
            rappelRepository.save(appel);
            if (appel.getMotifAppel() == MotifAppel.CONFIRMATION_RDV
                    || appel.getMotifAppel() == MotifAppel.ALERTE_CRITIQUE) {
                gererPatienteNonJointeEtEscalade(appel, now);
            }
        }

        return rappelMapper.toResponse(appel);
    }

    private boolean executerUnRappel(Rappel rappel, Instant now) {
        rappel.setStatutExecution(StatutExecutionRappel.EN_COURS);
        rappel.setNombreTentatives(rappel.getNombreTentatives() + 1);

        try {
            ProviderSendResult result;
            if (rappel instanceof MessageSms sms) {
                result = gatewayService.envoyerSmsAvecSecours(
                        sms.getId(), sms.getDestinataireTelephone(), sms.getExpediteur(), sms.getContenu()
                );
            } else if (rappel instanceof AppelVocal appel) {
                result = gatewayService.lancerAppelVocal(
                        appel.getId(), appel.getDestinataireTelephone(), appel.getScriptVocal()
                );
            } else {
                throw new IllegalStateException("Type de rappel non supporté : " + rappel.getClass().getSimpleName());
            }

            rappel.setStatutExecution(StatutExecutionRappel.ENVOYE);
            rappel.setDateDeclenchement(now);
            rappel.setFournisseurUtilise(result.fournisseur());
            rappel.setBasculementSecours(result.basculementSecours());
            rappel.setReferenceExterne(tronquerReference(result.referenceExterne()));
            rappel.setDerniereErreur(null);
            rappel.setProchaineTentative(null);
            if (rappel instanceof AppelVocal appel) {
                // Réinitialise l'état vocal en attente de réponse DTMF lors d'une nouvelle tentative
                appel.setResultatAppel(ResultatAppel.EN_ATTENTE);
            }
            rappelRepository.save(rappel);

            if (result.basculementSecours()) {
                journalAccesService.enregistrer(
                        null,
                        "SYSTEM_COMMUNICATION",
                        TypeEvenementAcces.PROVIDER_FALLBACK_TRIGGERED,
                        true,
                        null,
                        "Basculement SMS vers " + result.fournisseur() + " pour le rappel #" + rappel.getId()
                );
            }
            return true;
        } catch (ProviderCommunicationException ex) {
            // ENF-21 : un échec n'est JAMAIS compté comme envoyé
            rappel.setStatutExecution(StatutExecutionRappel.ECHEC);
            rappel.setFournisseurUtilise(ex.getFournisseur());
            rappel.setDerniereErreur(tronquerErreur(ex.getMessage()));

            MotifAppel motif = (rappel instanceof AppelVocal av) ? av.getMotifAppel() : null;
            if (ex.isRetryable() && rappel.peutEtreRetente()) {
                Instant prochaine = timeWindowGuard.calculerProchainCreneauAutorise(
                        rappel.getTypeRappel(),
                        motif,
                        now.plus(Duration.ofMinutes(properties.effectiveRetryDelayMinutes()))
                );
                rappel.setProchaineTentative(prochaine);
            } else {
                rappel.setProchaineTentative(null);
                if (rappel instanceof AppelVocal appel) {
                    appel.setResultatAppel(ResultatAppel.ECHEC_TECHNIQUE);
                    if (appel.getMotifAppel() == MotifAppel.CONFIRMATION_RDV
                            || appel.getMotifAppel() == MotifAppel.ALERTE_CRITIQUE) {
                        gererPatienteNonJointeEtEscalade(appel, now);
                    }
                }
            }
            rappelRepository.save(rappel);
            return false;
        }
    }

    /**
     * Après épuisement des tentatives d'appel vers la patiente :
     * 1. Notifie le Module 3 du statut NON_JOINTE (PAT-04 Scénario 2).
     * 2. Programme automatiquement un appel vers l'accompagnant mentionnant le CSPS sans donnée médicale (ACC-01 / PAT-09).
     */
    private void gererPatienteNonJointeEtEscalade(AppelVocal appelPatiente, Instant now) {
        Long rdvId = appelPatiente.getRendezVousId();
        if (rdvId != null) {
            rendezVousCallbackProvider.ifAvailable(cb -> cb.onPatienteNonJointe(rdvId));
        }

        if (appelPatiente.getAccompagnantTelephone() == null
                || appelPatiente.getAccompagnantTelephone().isBlank()
                || appelPatiente.isEscaladeEffectuee()) {
            return;
        }

        Long appelCspsId = appelPatiente.getCspsId();
        String nomCsps = appelCspsId != null
                ? cspsRepository.findById(appelCspsId).map(Csps::getNom).orElse("votre centre de sante")
                : "votre centre de sante";

        MotifAppel motifEscalade = (appelPatiente.getMotifAppel() == MotifAppel.ALERTE_CRITIQUE)
                ? MotifAppel.ALERTE_CRITIQUE
                : MotifAppel.RELANCE_ACCOMPAGNANT;

        String scriptEscalade = (motifEscalade == MotifAppel.ALERTE_CRITIQUE)
                ? smsContentPolicy.construireScriptAlerteCritique(nomCsps)
                : "Bonjour, ici SafeMama du " + nomCsps
                        + ". Votre proche n'a pas pu etre jointe pour son rendez-vous au centre. "
                        + "Merci de lui rappeler de passer au " + nomCsps + " avec son carnet bleu.";

        Instant dateEscalade = timeWindowGuard.calculerProchainCreneauAutorise(
                TypeRappel.APPEL_VOCAL, motifEscalade, now
        );

        AppelVocal appelAccompagnant = AppelVocal.builder()
                .rendezVousId(appelPatiente.getRendezVousId())
                .patienteId(appelPatiente.getPatienteId())
                .cspsId(appelPatiente.getCspsId())
                .rappelParent(appelPatiente)
                .typeDestinataire(TypeDestinataire.ACCOMPAGNANT)
                .destinataireNom(appelPatiente.getAccompagnantNom())
                .destinataireTelephone(appelPatiente.getAccompagnantTelephone())
                .dateProgrammation(dateEscalade)
                .prochaineTentative(dateEscalade)
                .statutExecution(StatutExecutionRappel.PROGRAMME)
                .maxTentatives(properties.effectiveMaxAttempts())
                .motifAppel(motifEscalade)
                .scriptVocal(scriptEscalade)
                .resultatAppel(ResultatAppel.EN_ATTENTE)
                .escaladeEffectuee(Boolean.FALSE)
                .build();

        rappelRepository.save(appelAccompagnant);
        appelPatiente.setEscaladeEffectuee(Boolean.TRUE);
        rappelRepository.save(appelPatiente);

        log.info("Escalade accompagnant programmée (appel #{}) suite à non-réponse de l'appel #{}",
                appelAccompagnant.getId(), appelPatiente.getId());
    }

    private boolean estEncoreEligible(Rappel rappel, Instant now) {
        return STATUTS_ELIGIBLES.contains(rappel.getStatutExecution())
                && rappel.peutEtreRetente()
                && (rappel.getProchaineTentative() == null || !rappel.getProchaineTentative().isAfter(now));
    }

    private Rappel chargerRappelAvecControleCsps(Long rappelId, AuthenticatedUser currentUser) {
        Rappel rappel = rappelRepository.findById(rappelId)
                .orElseThrow(() -> new ResourceNotFoundException("Rappel introuvable : " + rappelId));
        verifierAccesCsps(rappel, currentUser);
        return rappel;
    }

    private Rappel chargerRappelPourModification(Long rappelId, AuthenticatedUser currentUser) {
        Rappel rappel = rappelRepository.findByIdForUpdate(rappelId)
                .orElseThrow(() -> new ResourceNotFoundException("Rappel introuvable : " + rappelId));
        verifierAccesCsps(rappel, currentUser);
        return rappel;
    }

    private void verifierAccesCsps(Rappel rappel, AuthenticatedUser currentUser) {
        if (!currentUser.isAdmin() && !currentUser.canAccessCsps(rappel.getCspsId())) {
            throw new ForbiddenAccessException("Accès refusé aux communications d'un autre CSPS");
        }
    }

    private Long determinerCspsFiltre(Long cspsIdDemande, AuthenticatedUser currentUser) {
        if (currentUser.isAdmin()) {
            return cspsIdDemande;
        }
        if (cspsIdDemande != null && !currentUser.canAccessCsps(cspsIdDemande)) {
            throw new ForbiddenAccessException("Accès refusé aux communications d'un autre CSPS");
        }
        if (currentUser.cspsId() == null) {
            throw new ForbiddenAccessException("Aucun CSPS rattaché à votre compte");
        }
        return currentUser.cspsId();
    }

    private String tronquerErreur(String message) {
        if (message == null || message.isBlank()) {
            return "Erreur fournisseur inconnue";
        }
        return message.length() <= 500 ? message : message.substring(0, 497) + "...";
    }

    private String tronquerReference(String reference) {
        if (reference == null || reference.isBlank()) {
            return null;
        }
        return reference.length() <= 120 ? reference : reference.substring(0, 120);
    }
}
