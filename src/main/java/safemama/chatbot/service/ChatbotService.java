package safemama.chatbot.service;

import safemama.chatbot.config.ChatbotProperties;
import safemama.chatbot.dto.ChatbotResponseDTO;
import safemama.chatbot.dto.ChatbotStatsDTO;
import safemama.chatbot.dto.HistoriqueItemDTO;
import safemama.chatbot.dto.MessageEducatifDTO;
import safemama.chatbot.exception.AccesSessionRefuseException;
import safemama.common.exception.ForbiddenAccessException;
import safemama.chatbot.exception.QuestionInvalideException;
import safemama.chatbot.model.Chatbot;
import safemama.chatbot.model.MessageEducatif;
import safemama.chatbot.model.NiveauGravite;
import safemama.chatbot.model.RoleUtilisateur;
import safemama.chatbot.port.BaseConnaissancePort;
import safemama.chatbot.port.CentreSantePort;
import safemama.chatbot.port.CurrentUserPort;
import safemama.chatbot.port.dto.ExtraitDocumentaire;
import safemama.chatbot.port.dto.InfoCsps;
import safemama.chatbot.port.dto.UtilisateurConnecte;
import safemama.communication.dto.AlerteCritiqueAppelRequest;
import safemama.communication.service.AlerteCritiqueAppelPort;
import safemama.chatbot.repository.ChatbotRepository;
import safemama.chatbot.repository.MessageEducatifRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ChatbotService implements IChatbotOperations {

    private static final Logger log = LoggerFactory.getLogger(ChatbotService.class);

    public static final String MESSAGE_LIMITE =
            "Information non disponible dans nos guides validés. Veuillez consulter un professionnel de santé ou votre CSPS.";

    private static final List<String> MOTS_CLES_CRITIQUES = List.of(
            "saignement", "hemorragie", "convulsion", "perte des eaux",
            "ne sent plus bebe", "baisse mouvements foetaux", "douleur abdominale intense",
            "fievre elevee", "evanouissement", "difficulte respiratoire"
    );

    private static final List<String> MOTS_CLES_MODERES = List.of(
            "maux de tete severes", "troubles visuels", "gonflement visage",
            "vomissements persistants", "brulures urinaires", "contractions precoces", "fievre"
    );

    private final CurrentUserPort currentUserPort;
    private final BaseConnaissancePort baseConnaissancePort;
    private final CentreSantePort centreSantePort;
    private final AnonymisationService anonymisationService;
    private final GardeFouService gardeFouService;
    private final MistralClientService mistralClientService;
    private final ChatbotRepository chatbotRepository;
    private final MessageEducatifRepository messageEducatifRepository;
    private final AlerteCritiqueAppelPort alerteCritiqueAppelPort;
    private final ChatbotProperties properties;

    public ChatbotService(CurrentUserPort currentUserPort,
                          BaseConnaissancePort baseConnaissancePort,
                          CentreSantePort centreSantePort,
                          AnonymisationService anonymisationService,
                          GardeFouService gardeFouService,
                          MistralClientService mistralClientService,
                          ChatbotRepository chatbotRepository,
                          MessageEducatifRepository messageEducatifRepository,
                          AlerteCritiqueAppelPort alerteCritiqueAppelPort,
                          ChatbotProperties properties) {
        this.currentUserPort = currentUserPort;
        this.baseConnaissancePort = baseConnaissancePort;
        this.centreSantePort = centreSantePort;
        this.anonymisationService = anonymisationService;
        this.gardeFouService = gardeFouService;
        this.mistralClientService = mistralClientService;
        this.chatbotRepository = chatbotRepository;
        this.messageEducatifRepository = messageEducatifRepository;
        this.alerteCritiqueAppelPort = alerteCritiqueAppelPort;
        this.properties = properties;
    }

    @Override
    @Transactional
    public ChatbotResponseDTO recevoirPrompt(String prompt, String sessionId) {
        UtilisateurConnecte user = currentUserPort.getUtilisateurCourant();
        String promptNettoye = nettoyerEtValider(prompt, user.role());
        String effectiveSessionId = (sessionId == null || sessionId.isBlank())
                ? UUID.randomUUID().toString()
                : sessionId.trim();

        // Point C audit : contrôle de propriété de session AVANT toute écriture
        if (user.role() != RoleUtilisateur.ADMIN
                && chatbotRepository.existsBySessionIdAndUtilisateurIdNot(effectiveSessionId, user.id())) {
            throw new AccesSessionRefuseException("Cette session appartient à un autre utilisateur.");
        }

        if (user.role() == RoleUtilisateur.MEDECIN) {
            String reponse = genererReponse(promptNettoye, RoleUtilisateur.MEDECIN, List.of());
            Chatbot saved = sauvegarder(promptNettoye, reponse, effectiveSessionId, user, NiveauGravite.AUCUN, false);
            log.info("Chatbot message traité: sessionId={}, role={}, gravite=AUCUN", effectiveSessionId, user.role());
            return new ChatbotResponseDTO(
                    saved.getId(), effectiveSessionId, reponse,
                    NiveauGravite.AUCUN, false, true, List.of(), saved.getDateCreation()
            );
        }

        // Point D audit : minimisation / anonymisation avant persistance en base
        String promptAnonymise = anonymisationService.anonymiser(promptNettoye, user.nomComplet());

        // Flux PATIENTE : coupe-circuit sécurité prioritaire
        NiveauGravite gravite = detecterMotsClesARisque(promptNettoye);
        if (gravite == NiveauGravite.CRITIQUE || gravite == NiveauGravite.MODEREE) {
            String alerte = orienterVersCSPS(promptNettoye, user.id(), gravite);
            if (gravite == NiveauGravite.CRITIQUE) {
                declenchnerAlertesCritiques(user, effectiveSessionId);
            }
            Chatbot saved = sauvegarder(promptAnonymise, alerte, effectiveSessionId, user, gravite, true);
            log.info("Coupe-circuit activé: sessionId={}, role={}, gravite={}, orientationCsps=true",
                    effectiveSessionId, user.role(), gravite);
            return new ChatbotResponseDTO(
                    saved.getId(), effectiveSessionId, alerte,
                    gravite, true, true, List.of(), saved.getDateCreation()
            );
        }

        // Flux RAG Nominal
        List<ExtraitDocumentaire> sources = baseConnaissancePort.rechercherContenusPertinents(promptNettoye);
        if (sources.isEmpty()) {
            Chatbot saved = sauvegarder(promptAnonymise, MESSAGE_LIMITE, effectiveSessionId, user, gravite, true);
            log.info("RAG sans source: sessionId={}, role={}, gravite={}", effectiveSessionId, user.role(), gravite);
            return new ChatbotResponseDTO(
                    saved.getId(), effectiveSessionId, MESSAGE_LIMITE,
                    gravite, true, false, List.of(), saved.getDateCreation()
            );
        }
        String reponse;
        boolean infoDisponible = true;
        boolean orientationPro = false;
        List<String> references = sources.stream()
                .map(ExtraitDocumentaire::referenceSource)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        try {
            String brute = genererReponse(promptAnonymise, RoleUtilisateur.PATIENTE, sources);
            if (!gardeFouService.estConforme(brute)) {
                reponse = MESSAGE_LIMITE;
                infoDisponible = false;
                orientationPro = true;
                references = List.of();
            } else {
                reponse = brute;
            }
        } catch (Exception ex) {
            log.warn("Échec appel Mistral, fallback sur message de limite: sessionId={}", effectiveSessionId);
            reponse = MESSAGE_LIMITE;
            infoDisponible = false;
            orientationPro = true;
            references = List.of();
        }

        Chatbot saved = sauvegarder(promptAnonymise, reponse, effectiveSessionId, user, gravite, orientationPro);
        log.info("RAG traité: sessionId={}, role={}, gravite={}, infoDisponible={}",
                effectiveSessionId, user.role(), gravite, infoDisponible);
        return new ChatbotResponseDTO(
                saved.getId(), effectiveSessionId, reponse,
                gravite, orientationPro, infoDisponible, references, saved.getDateCreation()
        );
    }

    @Override
    @Transactional
    public MessageEducatifDTO redigerConseilMedecin(String prompt) {
        UtilisateurConnecte user = currentUserPort.getUtilisateurCourant();
        // Rédaction de conseils éditoriaux réservée au médecin : ne s'applique pas à
        // n'importe quel agent de santé (Sage-femme, infirmier, aide-soignant…).
        if (!user.isMedecin()) {
            throw new ForbiddenAccessException(
                    "Seul le médecin peut rédiger un conseil éditorial — l'agent de santé courant n'est pas médecin.");
        }
        String promptNettoye = nettoyerEtValider(prompt, RoleUtilisateur.MEDECIN);
        String brouillon = genererReponse(promptNettoye, RoleUtilisateur.MEDECIN, List.of());

        MessageEducatif entity = new MessageEducatif();
        entity.setTitre("Brouillon éditorial — " + (promptNettoye.length() > 50 ? promptNettoye.substring(0, 50) + "..." : promptNettoye));
        entity.setContenu(brouillon);
        entity.setCategorie("À classer");
        entity.setReferenceSource("Rédigé avec l'assistant éditorial SafeMama");
        entity.setPublie(false);
        entity.setMedecinAuteurId(user.id());
        MessageEducatif saved = messageEducatifRepository.save(entity);

        return new MessageEducatifDTO(
                saved.getId(), saved.getTitre(), saved.getContenu(),
                saved.getCategorie(), saved.getReferenceSource(),
                saved.isPublie(), saved.getMedecinAuteurId(), saved.getDatePublication(),
                user.nomComplet(), user.fonction()
        );
    }

    @Override
    public NiveauGravite detecterMotsClesARisque(String prompt) {
        String normalized = normaliser(prompt);
        for (String motCle : MOTS_CLES_CRITIQUES) {
            if (normalized.contains(motCle)) {
                return NiveauGravite.CRITIQUE;
            }
        }
        for (String motCle : MOTS_CLES_MODERES) {
            if (normalized.contains(motCle)) {
                return NiveauGravite.MODEREE;
            }
        }
        return NiveauGravite.AUCUN;
    }

    @Override
    public String orienterVersCSPS(String prompt, Long patienteId, NiveauGravite gravite) {
        InfoCsps csps = centreSantePort.trouverCspsPlusProche(patienteId)
                .orElse(new InfoCsps("CSPS le plus proche", "votre localité", null));
        String telephone = csps.telephone();
        String telephoneSegment = (telephone != null && !telephone.isBlank()) ? " (tél. : " + telephone + ")" : "";

        if (gravite == NiveauGravite.CRITIQUE) {
            return String.format(
                    "ALERTE URGENTE : Vos symptômes nécessitent une prise en charge immédiate. " +
                    "Rendez-vous sans délai au %s (%s) ou appelez le %s%s.",
                    csps.nomCsps(), csps.quartier(), properties.getUrgence().getNumero(),
                    telephoneSegment);
        }
        return String.format(
                "Votre message évoque un symptôme à surveiller. " +
                "Veuillez consulter rapidement un professionnel de santé au %s (%s)%s.",
                csps.nomCsps(), csps.quartier(), telephoneSegment);
    }

    /**
     * Déclenche l'appel vocal d'alerte critique au travers du port Module 4.
     * Le script ne contient jamais de symptôme ni de diagnostic (PAT-09).
     * Si la patiente n'a pas de téléphone enregistré, l'appel est omis (log + réponse inchangée)
     * plutôt que d'inventer un numéro — meilleure orientation vers CSPS.
     */
    private void declenchnerAlertesCritiques(UtilisateurConnecte user, String sessionId) {
        String telephone = user.telephone();
        if (telephone == null || telephone.isBlank()) {
            log.warn("Alerte critique déclenchée à l'enregistrement sans téléphone de la patiente (sessionId={}, userId={})",
                    sessionId, user.id());
            return;
        }
        try {
            alerteCritiqueAppelPort.declencherAppelAlerteCritique(new AlerteCritiqueAppelRequest(
                    user.id(),
                    null,
                    "votre centre de santé",
                    user.nomComplet(),
                    telephone,
                    null,
                    null,
                    true
            ));
        } catch (Exception ex) {
            log.warn("Échec du déclenchement de l'appel d'alerte critique (sessionId={})", sessionId);
        }
    }

    @Override
    public String genererReponse(String prompt, RoleUtilisateur role, List<ExtraitDocumentaire> sources) {
        return mistralClientService.appelerMistral(prompt, role, sources);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HistoriqueItemDTO> obtenirHistorique(String sessionId) {
        UtilisateurConnecte user = currentUserPort.getUtilisateurCourant();
        List<Chatbot> messages = chatbotRepository.findBySessionIdOrderByDateCreationAsc(sessionId);

        if (user.role() != RoleUtilisateur.ADMIN) {
            boolean contientAutreUtilisateur = messages.stream()
                    .anyMatch(m -> !m.getUtilisateurId().equals(user.id()));
            if (contientAutreUtilisateur) {
                throw new AccesSessionRefuseException("Vous n'êtes pas autorisé à consulter cette session.");
            }
        }

        return messages.stream()
                .map(m -> new HistoriqueItemDTO(
                        m.getId(), m.getPrompt(), m.getReponse(),
                        m.getGraviteDetectee(), m.isOrientationCspsEffectuee(), m.getDateCreation()
                ))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ChatbotStatsDTO obtenirStatistiques() {
        long totalMessages = chatbotRepository.count();
        long totalSessions = chatbotRepository.countDistinctSessions();
        long totalOrientations = chatbotRepository.countByOrientationCspsEffectueeTrue();
        double taux = totalMessages == 0 ? 0.0 : (double) totalOrientations / totalMessages;

        Map<NiveauGravite, Long> parGravite = new EnumMap<>(NiveauGravite.class);
        for (Object[] row : chatbotRepository.countGroupByGravite()) {
            parGravite.put((NiveauGravite) row[0], (Long) row[1]);
        }

        Map<String, Long> themes = messageEducatifRepository.findByPublieTrue().stream()
                .map(m -> m.getCategorie() == null ? "Non classé" : m.getCategorie())
                .collect(Collectors.groupingBy(c -> c, Collectors.counting()));

        return new ChatbotStatsDTO(totalSessions, totalMessages, totalOrientations, taux, parGravite, themes);
    }

    private String nettoyerEtValider(String prompt, RoleUtilisateur role) {
        if (prompt == null) {
            throw new QuestionInvalideException("Le message ne peut pas être vide.");
        }
        String nettoye = prompt
                .replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", "")
                .replaceAll("<[^>]*>", "")
                .trim();
        ChatbotProperties.RoleBounds bounds = (role == RoleUtilisateur.MEDECIN)
                ? properties.getValidation().getMedecin()
                : properties.getValidation().getPatiente();

        if (nettoye.isEmpty() || nettoye.length() < bounds.getMinLength() || nettoye.length() > bounds.getMaxLength()) {
            throw new QuestionInvalideException(String.format(
                    "Le message doit contenir entre %d et %d caractères.",
                    bounds.getMinLength(), bounds.getMaxLength()
            ));
        }
        return nettoye;
    }

    private Chatbot sauvegarder(String prompt, String reponse, String sessionId,
                                UtilisateurConnecte user, NiveauGravite gravite, boolean orientationCsps) {
        Chatbot entity = new Chatbot();
        entity.setPrompt(prompt);
        entity.setReponse(reponse);
        entity.setSessionId(sessionId);
        entity.setUtilisateurId(user.id());
        entity.setRoleUtilisateur(user.role());
        entity.setGraviteDetectee(gravite);
        entity.setOrientationCspsEffectuee(orientationCsps);
        entity.setDateCreation(LocalDateTime.now());
        return chatbotRepository.save(entity);
    }

    private String normaliser(String input) {
        if (input == null) return "";
        return Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();
    }
}
