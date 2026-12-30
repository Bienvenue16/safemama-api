
package safemama.patiente.service;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import safemama.Entity.Accompagnant;
import safemama.Entity.Patiente;
import safemama.Entity.CanalCommunication;
import safemama.Entity.CanalConsultation;
import safemama.Entity.ProfilAlphabetisation;
import safemama.Entity.StatutMaternite;
import safemama.Entity.LienDeParente;
import safemama.admin.entity.Csps;
import safemama.admin.repository.CspsRepository;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ForbiddenAccessException;
import safemama.common.exception.ResourceNotFoundException;
import safemama.common.util.PhoneNumberUtils;
import safemama.patiente.dto.CreatePatienteRequest;
import safemama.patiente.dto.PatienteResponse;
import safemama.security.config.AuthenticatedUser;
import safemama.security.entity.Role;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.UtilisateurRepository;
import safemama.Repository.PatienteRepository;
import safemama.Repository.DossierSuiviRepository;
import safemama.Repository.ConsultationRepository;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PatienteServiceTest {

    @Mock
    private PatienteRepository patienteRepository;

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @Mock
    private CspsRepository cspsRepository;

    @Mock
    private DossierSuiviRepository dossierSuiviRepository;

    @Mock
    private ConsultationRepository consultationRepository;

    @InjectMocks
    private PatienteService patienteService;

    private static final Long AGENT_ID = 1L;
    private static final Long CSPS_ID = 10L;

    private AuthenticatedUser agentConnecte() {
        return new AuthenticatedUser(
                AGENT_ID,
                "70123456",
                Role.AGENT_SANTE,
                CSPS_ID,
                "Village test"
        );
    }

    private CreatePatienteRequest request(
            Boolean consentement,
            Long cspsId,
            CreatePatienteRequest.AccompagnantRequest accompagnant) {

        return new CreatePatienteRequest(
                "OUEDRAOGO",
                "Aminata",
                25,
                "Village test",
                "Secteur 1",
                ProfilAlphabetisation.values()[0],
                StatutMaternite.values()[0],
                CanalCommunication.values()[0],
                CanalConsultation.values()[0],
                "70123456",
                consentement,
                cspsId,
                accompagnant
        );
    }

    private Utilisateur agentActif(Csps csps) {
    Utilisateur agent = mock(Utilisateur.class);

    lenient().when(agent.isActif()).thenReturn(true);
    lenient().when(agent.getRole()).thenReturn(Role.AGENT_SANTE);
    lenient().when(agent.getCsps()).thenReturn(csps);

    return agent;
}

    private Csps cspsActif() {
    Csps csps = mock(Csps.class);

    lenient().when(csps.getId()).thenReturn(CSPS_ID);
    lenient().when(csps.getNom()).thenReturn("CSPS de test");
    lenient().when(csps.isActif()).thenReturn(true);

    return csps;
}

    private void preparerAgent(Csps csps) {
    Utilisateur agent = agentActif(csps);

    lenient().when(utilisateurRepository.findWithCspsById(AGENT_ID))
            .thenReturn(Optional.of(agent));

    lenient().when(cspsRepository.findById(CSPS_ID))
            .thenReturn(Optional.of(csps));
}
    @Test
    void doitCreerUnePatientePourUnAgentDuBonCsps() {
        Csps csps = cspsActif();
        preparerAgent(csps);

        when(patienteRepository.save(any(Patiente.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PatienteResponse response = patienteService.creerPatiente(
                request(true, CSPS_ID, null),
                agentConnecte()
        );

        ArgumentCaptor<Patiente> captor =
                ArgumentCaptor.forClass(Patiente.class);

        verify(patienteRepository).save(captor.capture());

        Patiente patiente = captor.getValue();

        assertNotNull(response);
        assertEquals("OUEDRAOGO", response.nom());
        assertEquals("Aminata", response.prenom());
        assertEquals(CSPS_ID, response.cspsId());

        assertEquals("OUEDRAOGO", patiente.getNom());
        assertEquals("Aminata", patiente.getPrenom());
        assertEquals(
                PhoneNumberUtils.normalize("70123456"),
                patiente.getNumeroTelephone()
        );
        assertEquals(CSPS_ID, patiente.getCsps().getId());
        assertNotNull(patiente.getConsentementDate());

        verify(patienteRepository, times(1)).save(any(Patiente.class));
    }

    @Test
    void doitRefuserUnUtilisateurNull() {
        assertThrows(
                ForbiddenAccessException.class,
                () -> patienteService.creerPatiente(
                        request(true, CSPS_ID, null),
                        null
                )
        );

        verifyNoInteractions(patienteRepository);
    }

    @Test
    void doitRefuserUnUtilisateurQuiNEstPasAgentDeSante() {
        AuthenticatedUser admin = new AuthenticatedUser(
                2L,
                "70111111",
                Role.ADMIN,
                CSPS_ID,
                "Village test"
        );

        assertThrows(
                ForbiddenAccessException.class,
                () -> patienteService.creerPatiente(
                        request(true, CSPS_ID, null),
                        admin
                )
        );

        verifyNoInteractions(utilisateurRepository);
        verifyNoInteractions(patienteRepository);
    }

    @Test
    void doitRefuserUnAgentIntrouvable() {
        when(utilisateurRepository.findWithCspsById(AGENT_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> patienteService.creerPatiente(
                        request(true, CSPS_ID, null),
                        agentConnecte()
                )
        );

        verifyNoInteractions(patienteRepository);
    }

    @Test
    void doitRefuserUnCompteAgentDesactive() {
        Utilisateur agent = mock(Utilisateur.class);

        when(utilisateurRepository.findWithCspsById(AGENT_ID))
                .thenReturn(Optional.of(agent));
        when(agent.isActif()).thenReturn(false);

        assertThrows(
                ForbiddenAccessException.class,
                () -> patienteService.creerPatiente(
                        request(true, CSPS_ID, null),
                        agentConnecte()
                )
        );

        verifyNoInteractions(patienteRepository);
    }

    @Test
    void doitRefuserUnRoleDifferentDeCeluiEnregistreEnBase() {
        Utilisateur agent = mock(Utilisateur.class);

        when(utilisateurRepository.findWithCspsById(AGENT_ID))
                .thenReturn(Optional.of(agent));
        when(agent.isActif()).thenReturn(true);
        when(agent.getRole()).thenReturn(Role.ADMIN);

        assertThrows(
                ForbiddenAccessException.class,
                () -> patienteService.creerPatiente(
                        request(true, CSPS_ID, null),
                        agentConnecte()
                )
        );

        verifyNoInteractions(patienteRepository);
    }

    @Test
    void doitRefuserUneInscriptionSansConsentement() {
        Csps csps = cspsActif();
        preparerAgent(csps);

        assertThrows(
                BusinessException.class,
                () -> patienteService.creerPatiente(
                        request(false, CSPS_ID, null),
                        agentConnecte()
                )
        );

        verifyNoInteractions(patienteRepository);
        verifyNoInteractions(cspsRepository);
    }

    @Test
    void doitRefuserUnAgentSansCsps() {
        Utilisateur agent = agentActif(null);

        when(utilisateurRepository.findWithCspsById(AGENT_ID))
                .thenReturn(Optional.of(agent));

        assertThrows(
                ForbiddenAccessException.class,
                () -> patienteService.creerPatiente(
                        request(true, null, null),
                        agentConnecte()
                )
        );

        verifyNoInteractions(patienteRepository);
        verifyNoInteractions(cspsRepository);
    }

    @Test
    void doitRefuserUnAutreCspsQueCeluiDeLAgent() {
        Csps csps = cspsActif();
        preparerAgent(csps);

        assertThrows(
                ForbiddenAccessException.class,
                () -> patienteService.creerPatiente(
                        request(true, 99L, null),
                        agentConnecte()
                )
        );

        verifyNoInteractions(patienteRepository);
    }

    @Test
void doitRefuserUnCspsIntrouvable() {
    Csps csps = cspsActif();
    Utilisateur agent = agentActif(csps);

    when(utilisateurRepository.findWithCspsById(AGENT_ID))
            .thenReturn(Optional.of(agent));

    when(cspsRepository.findById(CSPS_ID))
            .thenReturn(Optional.empty());

    assertThrows(
            ResourceNotFoundException.class,
            () -> patienteService.creerPatiente(
                    request(true, CSPS_ID, null),
                    agentConnecte()
            )
    );

    verifyNoInteractions(patienteRepository);
}
    @Test
    void doitRefuserUnCspsDesactive() {
        Csps csps = cspsActif();
        when(csps.isActif()).thenReturn(false);
        preparerAgent(csps);

        assertThrows(
                BusinessException.class,
                () -> patienteService.creerPatiente(
                        request(true, CSPS_ID, null),
                        agentConnecte()
                )
        );

        verifyNoInteractions(patienteRepository);
    }

    @Test
    void doitCreerLaPatienteAvecSonAccompagnant() {
        Csps csps = cspsActif();
        preparerAgent(csps);

        CreatePatienteRequest.AccompagnantRequest accompagnantRequest =
                new CreatePatienteRequest.AccompagnantRequest(
                        "TRAORE",
                        "Mariam",
                        "76123456",
                        LienDeParente.values()[0]
                );

        when(patienteRepository.save(any(Patiente.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        patienteService.creerPatiente(
                request(true, CSPS_ID, accompagnantRequest),
                agentConnecte()
        );

        ArgumentCaptor<Patiente> captor =
                ArgumentCaptor.forClass(Patiente.class);

        verify(patienteRepository).save(captor.capture());

        Accompagnant accompagnant =
                captor.getValue().getAccompagnant();

        assertNotNull(accompagnant);
        assertEquals("TRAORE", accompagnant.getNom());
        assertEquals("Mariam", accompagnant.getPrenom());
        assertEquals(
                PhoneNumberUtils.normalize("76123456"),
                accompagnant.getNumeroTelephone()
        );
    }
}
