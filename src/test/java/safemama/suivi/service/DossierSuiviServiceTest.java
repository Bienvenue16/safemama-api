package safemama.suivi.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import safemama.Entity.DossierSuivi;
import safemama.Entity.Patiente;
import safemama.Entity.TypeDateReference;
import safemama.Repository.ConsultationRepository;
import safemama.Repository.DossierSuiviRepository;
import safemama.Repository.NourrissonRepository;
import safemama.Repository.PatienteRepository;
import safemama.admin.entity.Csps;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ForbiddenAccessException;
import safemama.security.config.AuthenticatedUser;
import safemama.security.entity.Role;
import safemama.suivi.dto.CreateDossierSuiviRequest;
import safemama.suivi.repository.EcheanceSuiviRepository;
import safemama.suivi.repository.VaccinationRepository;

@ExtendWith(MockitoExtension.class)
class DossierSuiviServiceTest {

    @Mock
    private DossierSuiviRepository dossierSuiviRepository;

    @Mock
    private PatienteRepository patienteRepository;

    @Mock
    private ConsultationRepository consultationRepository;

    @Mock
    private EcheanceSuiviRepository echeanceSuiviRepository;

    @Mock
    private VaccinationRepository vaccinationRepository;

    @Mock
    private CalendrierCpnService calendrierCpnService;

    @Mock
    private NourrissonRepository nourrissonRepository;

    @InjectMocks
    private DossierSuiviService service;

    @Test
    void doitCreerUnDossierPourUnAgentDuBonCsps() {
        Csps csps = Csps.builder()
                .id(10L)
                .nom("CSPS de test")
                .localite("Ouagadougou")
                .actif(true)
                .build();

        Patiente patiente = Patiente.builder()
                .id(1L)
                .csps(csps)
                .build();

        AuthenticatedUser agent = new AuthenticatedUser(
                2L, "+22670112233", Role.AGENT_SANTE, 10L, "Secteur 1"
        );

        LocalDate dateReference = LocalDate.now();

        CreateDossierSuiviRequest request = new CreateDossierSuiviRequest(
                TypeDateReference.NAISSANCE_BEBE,
                dateReference
        );

        when(patienteRepository.findById(1L))
                .thenReturn(Optional.of(patiente));

        when(dossierSuiviRepository.existsByPatienteId(1L))
                .thenReturn(false);

        when(dossierSuiviRepository.save(any(DossierSuivi.class)))
                .thenAnswer(invocation -> {
                    DossierSuivi dossier = invocation.getArgument(0);
                    dossier.setId(100L);
                    return dossier;
                });

        var response = service.creerDossier(1L, request, agent);

        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.patienteId()).isEqualTo(1L);
        assertThat(response.typeDateReference())
                .isEqualTo(TypeDateReference.NAISSANCE_BEBE);
        assertThat(response.dateReference()).isEqualTo(dateReference);
        assertThat(response.dateDernieresRegles()).isNull();
        assertThat(response.datePrevueAccouchement()).isNull();

        verify(dossierSuiviRepository).save(any(DossierSuivi.class));
        verify(calendrierCpnService, never())
                .genererCalendrier(any(DossierSuivi.class));
    }

    @Test
    void doitRefuserUnDeuxiemeDossierPourLaMemePatiente() {
        Csps csps = Csps.builder().id(10L).build();

        Patiente patiente = Patiente.builder()
                .id(1L)
                .csps(csps)
                .build();

        AuthenticatedUser agent = new AuthenticatedUser(
                2L, "+22670112233", Role.AGENT_SANTE, 10L, "Secteur 1"
        );

        CreateDossierSuiviRequest request = new CreateDossierSuiviRequest(
                TypeDateReference.NAISSANCE_BEBE,
                LocalDate.now()
        );

        when(patienteRepository.findById(1L))
                .thenReturn(Optional.of(patiente));

        when(dossierSuiviRepository.existsByPatienteId(1L))
                .thenReturn(true);

        assertThatThrownBy(() -> service.creerDossier(1L, request, agent))
                .isInstanceOf(BusinessException.class);

        verify(dossierSuiviRepository, never()).save(any());
        verify(calendrierCpnService, never())
                .genererCalendrier(any(DossierSuivi.class));
    }

    @Test
    void doitRefuserLaCreationParUnAdministrateur() {
        Csps csps = Csps.builder().id(10L).build();

        Patiente patiente = Patiente.builder()
                .id(1L)
                .csps(csps)
                .build();

        AuthenticatedUser admin = new AuthenticatedUser(
                3L, "+22670000001", Role.ADMIN, null, null
        );

        CreateDossierSuiviRequest request = new CreateDossierSuiviRequest(
                TypeDateReference.NAISSANCE_BEBE,
                LocalDate.now()
        );

        when(patienteRepository.findById(1L))
                .thenReturn(Optional.of(patiente));

        assertThatThrownBy(() -> service.creerDossier(1L, request, admin))
                .isInstanceOf(ForbiddenAccessException.class);

        verify(dossierSuiviRepository, never()).save(any());
    }

    @Test
    void doitRefuserUnAgentRattacheAUnAutreCsps() {
        Csps csps = Csps.builder().id(20L).build();

        Patiente patiente = Patiente.builder()
                .id(1L)
                .csps(csps)
                .build();

        AuthenticatedUser agent = new AuthenticatedUser(
                2L, "+22670112233", Role.AGENT_SANTE, 10L, "Secteur 1"
        );

        CreateDossierSuiviRequest request = new CreateDossierSuiviRequest(
                TypeDateReference.NAISSANCE_BEBE,
                LocalDate.now()
        );

        when(patienteRepository.findById(1L))
                .thenReturn(Optional.of(patiente));

        assertThatThrownBy(() -> service.creerDossier(1L, request, agent))
                .isInstanceOf(ForbiddenAccessException.class);

        verify(dossierSuiviRepository, never()).save(any());
    }

    @Test
    void doitRefuserUneDateDeNaissanceDansLeFutur() {
        Csps csps = Csps.builder().id(10L).build();

        Patiente patiente = Patiente.builder()
                .id(1L)
                .csps(csps)
                .build();

        AuthenticatedUser agent = new AuthenticatedUser(
                2L, "+22670112233", Role.AGENT_SANTE, 10L, "Secteur 1"
        );

        CreateDossierSuiviRequest request = new CreateDossierSuiviRequest(
                TypeDateReference.NAISSANCE_BEBE,
                LocalDate.now().plusDays(1)
        );

        when(patienteRepository.findById(1L))
                .thenReturn(Optional.of(patiente));

        when(dossierSuiviRepository.existsByPatienteId(1L))
                .thenReturn(false);

        assertThatThrownBy(() -> service.creerDossier(1L, request, agent))
                .isInstanceOf(BusinessException.class);

        verify(dossierSuiviRepository, never()).save(any());
    }
}
