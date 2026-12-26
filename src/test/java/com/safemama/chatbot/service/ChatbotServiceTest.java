package com.safemama.chatbot.service;

import com.safemama.chatbot.config.ChatbotProperties;
import com.safemama.chatbot.dto.ChatbotResponseDTO;
import com.safemama.chatbot.dto.MessageEducatifDTO;
import com.safemama.chatbot.exception.AccesSessionRefuseException;
import com.safemama.chatbot.exception.QuestionInvalideException;
import com.safemama.chatbot.model.Chatbot;
import com.safemama.chatbot.model.MessageEducatif;
import com.safemama.chatbot.model.NiveauGravite;
import com.safemama.chatbot.model.RoleUtilisateur;
import com.safemama.chatbot.port.BaseConnaissancePort;
import com.safemama.chatbot.port.CentreSantePort;
import com.safemama.chatbot.port.CurrentUserPort;
import com.safemama.chatbot.port.dto.ExtraitDocumentaire;
import com.safemama.chatbot.port.dto.InfoCsps;
import com.safemama.chatbot.port.dto.UtilisateurConnecte;
import com.safemama.chatbot.repository.ChatbotRepository;
import com.safemama.chatbot.repository.MessageEducatifRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatbotServiceTest {

    @Mock private CurrentUserPort currentUserPort;
    @Mock private BaseConnaissancePort baseConnaissancePort;
    @Mock private CentreSantePort centreSantePort;
    @Mock private MistralClientService mistralClientService;
    @Mock private ChatbotRepository chatbotRepository;
    @Mock private MessageEducatifRepository messageEducatifRepository;
    @Mock private ApplicationEventPublisher eventPublisher;

    private ChatbotService chatbotService;

    @BeforeEach
    void setUp() {
        ChatbotProperties properties = new ChatbotProperties();
        chatbotService = new ChatbotService(
                currentUserPort,
                baseConnaissancePort,
                centreSantePort,
                new AnonymisationService(),
                new GardeFouService(),
                mistralClientService,
                chatbotRepository,
                messageEducatifRepository,
                eventPublisher,
                properties
        );

        lenient().when(chatbotRepository.save(any(Chatbot.class))).thenAnswer(inv -> {
            Chatbot c = inv.getArgument(0);
            c.setId(UUID.randomUUID());
            return c;
        });
    }

    @Test
    void testValidationPromptVideOuHtml() {
        when(currentUserPort.getUtilisateurCourant())
                .thenReturn(new UtilisateurConnecte(1L, "Amina Ouedraogo", RoleUtilisateur.PATIENTE));

        assertThatThrownBy(() -> chatbotService.recevoirPrompt("", "sess-1"))
                .isInstanceOf(QuestionInvalideException.class);
        assertThatThrownBy(() -> chatbotService.recevoirPrompt("<script>alert('x')</script>", "sess-1"))
                .isInstanceOf(QuestionInvalideException.class);
    }

    @Test
    void testCoupeCircuitPatienteMotCleCritique() {
        when(currentUserPort.getUtilisateurCourant())
                .thenReturn(new UtilisateurConnecte(1L, "Amina Ouedraogo", RoleUtilisateur.PATIENTE));
        when(centreSantePort.trouverCspsPlusProche(1L))
                .thenReturn(Optional.of(new InfoCsps("CSPS Secteur 15", "Ouaga", "25300000")));

        ChatbotResponseDTO response = chatbotService.recevoirPrompt(
                "J'ai un saignement abondant depuis ce matin", "sess-2"
        );

        assertThat(response.graviteDetectee()).isEqualTo(NiveauGravite.CRITIQUE);
        assertThat(response.orientationProfessionnel()).isTrue();
        assertThat(response.reponse()).contains("CSPS Secteur 15");
        verifyNoInteractions(baseConnaissancePort, mistralClientService);
    }

    @Test
    void testRagNominalPatienteAvecAnonymisation() {
        when(currentUserPort.getUtilisateurCourant())
                .thenReturn(new UtilisateurConnecte(1L, "Amina Ouedraogo", RoleUtilisateur.PATIENTE));
        ExtraitDocumentaire extrait = new ExtraitDocumentaire(
                UUID.randomUUID(), "Allaitement maternel",
                "L'allaitement exclusif est recommandé les 6 premiers mois.",
                "Allaitement", "Guide OMS 2024"
        );
        when(baseConnaissancePort.rechercherContenusPertinents(anyString()))
                .thenReturn(List.of(extrait));
        when(mistralClientService.appelerMistral(anyString(), eq(RoleUtilisateur.PATIENTE), anyList()))
                .thenReturn("L'allaitement exclusif est recommandé durant les 6 premiers mois.");

        ChatbotResponseDTO response = chatbotService.recevoirPrompt(
                "Je suis Amina Ouedraogo, appelez moi au +226 70 12 34 56 pour l'allaitement", "sess-3"
        );

        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
        verify(mistralClientService).appelerMistral(promptCaptor.capture(), eq(RoleUtilisateur.PATIENTE), anyList());
        String promptEnvoye = promptCaptor.getValue();
        assertThat(promptEnvoye).doesNotContain("+226 70 12 34 56").doesNotContain("Amina").doesNotContain("Ouedraogo");
        assertThat(promptEnvoye).contains("[TELEPHONE]").contains("[NOM]");
        assertThat(response.informationDisponible()).isTrue();
        assertThat(response.references()).containsExactly("Guide OMS 2024");
    }

    @Test
    void testSourceInsuffisante() {
        when(currentUserPort.getUtilisateurCourant())
                .thenReturn(new UtilisateurConnecte(1L, "Amina Ouedraogo", RoleUtilisateur.PATIENTE));
        when(baseConnaissancePort.rechercherContenusPertinents(anyString())).thenReturn(List.of());

        ChatbotResponseDTO response = chatbotService.recevoirPrompt("Question hors guide", "sess-4");

        assertThat(response.informationDisponible()).isFalse();
        assertThat(response.orientationProfessionnel()).isTrue();
        assertThat(response.reponse()).isEqualTo(ChatbotService.MESSAGE_LIMITE);
        verifyNoInteractions(mistralClientService);
    }

    @Test
    void testGardeFouPostIaBloquePrescriptionOuDosage() {
        when(currentUserPort.getUtilisateurCourant())
                .thenReturn(new UtilisateurConnecte(1L, "Amina Ouedraogo", RoleUtilisateur.PATIENTE));
        when(baseConnaissancePort.rechercherContenusPertinents(anyString()))
                .thenReturn(List.of(new ExtraitDocumentaire(UUID.randomUUID(), "Fatigue", "Reposez-vous.", "Grossesse", "Guide PNDS")));
        when(mistralClientService.appelerMistral(anyString(), eq(RoleUtilisateur.PATIENTE), anyList()))
                .thenReturn("Je vous prescris du fer 500 mg chaque matin.");

        ChatbotResponseDTO response = chatbotService.recevoirPrompt("Que faire en cas de fatigue ?", "sess-5");

        assertThat(response.informationDisponible()).isFalse();
        assertThat(response.orientationProfessionnel()).isTrue();
        assertThat(response.reponse()).isEqualTo(ChatbotService.MESSAGE_LIMITE);
    }

    @Test
    void testResilienceTimeoutMistral() {
        when(currentUserPort.getUtilisateurCourant())
                .thenReturn(new UtilisateurConnecte(1L, "Amina Ouedraogo", RoleUtilisateur.PATIENTE));
        when(baseConnaissancePort.rechercherContenusPertinents(anyString()))
                .thenReturn(List.of(new ExtraitDocumentaire(UUID.randomUUID(), "Nutrition", "Mangez équilibré.", "Nutrition", "Guide OMS")));
        when(mistralClientService.appelerMistral(anyString(), eq(RoleUtilisateur.PATIENTE), anyList()))
                .thenThrow(new RuntimeException("Read timed out"));

        ChatbotResponseDTO response = chatbotService.recevoirPrompt("Conseils nutrition grossesse", "sess-6");

        assertThat(response.informationDisponible()).isFalse();
        assertThat(response.orientationProfessionnel()).isTrue();
        assertThat(response.reponse()).isEqualTo(ChatbotService.MESSAGE_LIMITE);
    }

    @Test
    void testRoleMedecinSansCoupeCircuit() {
        when(currentUserPort.getUtilisateurCourant())
                .thenReturn(new UtilisateurConnecte(99L, "Dr Kabore", RoleUtilisateur.MEDECIN));
        when(mistralClientService.appelerMistral(anyString(), eq(RoleUtilisateur.MEDECIN), eq(List.of())))
                .thenReturn("Brouillon structuré sur la prise en charge des saignements.");
        when(messageEducatifRepository.save(any(MessageEducatif.class))).thenAnswer(inv -> {
            MessageEducatif m = inv.getArgument(0);
            m.setId(UUID.randomUUID());
            return m;
        });

        MessageEducatifDTO brouillon = chatbotService.redigerConseilMedecin(
                "Rédige un conseil vulgarisé sur le saignement au premier trimestre"
        );

        assertThat(brouillon.publie()).isFalse();
        assertThat(brouillon.medecinAuteurId()).isEqualTo(99L);
        assertThat(brouillon.contenu()).contains("Brouillon structuré");
        verifyNoInteractions(centreSantePort);
    }

    @Test
    void testIsolationDesSessions() {
        Chatbot msgAutre = new Chatbot();
        msgAutre.setId(UUID.randomUUID());
        msgAutre.setSessionId("sess-privee");
        msgAutre.setUtilisateurId(2L);
        msgAutre.setPrompt("Question privée");
        msgAutre.setReponse("Réponse");
        msgAutre.setGraviteDetectee(NiveauGravite.AUCUN);
        msgAutre.setDateCreation(LocalDateTime.now());

        when(currentUserPort.getUtilisateurCourant())
                .thenReturn(new UtilisateurConnecte(1L, "Amina Ouedraogo", RoleUtilisateur.PATIENTE));
        when(chatbotRepository.findBySessionIdOrderByDateCreationAsc("sess-privee"))
                .thenReturn(List.of(msgAutre));

        assertThatThrownBy(() -> chatbotService.obtenirHistorique("sess-privee"))
                .isInstanceOf(AccesSessionRefuseException.class);
    }

    @Test
    void testRefusEcritureDansSessionAutrui() {
        when(currentUserPort.getUtilisateurCourant())
                .thenReturn(new UtilisateurConnecte(1L, "Amina Ouedraogo", RoleUtilisateur.PATIENTE));
        when(chatbotRepository.existsBySessionIdAndUtilisateurIdNot("sess-autre", 1L))
                .thenReturn(true);

        assertThatThrownBy(() -> chatbotService.recevoirPrompt("Bonjour", "sess-autre"))
                .isInstanceOf(AccesSessionRefuseException.class);
        verifyNoInteractions(mistralClientService, baseConnaissancePort);
    }
}
