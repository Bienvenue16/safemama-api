
package safemama.suivi.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import safemama.Entity.Consultation;
import safemama.Entity.DossierSuivi;
import safemama.Entity.Patiente;
import safemama.Entity.TypeDateReference;
import safemama.Repository.ConsultationRepository;
import safemama.Repository.DossierSuiviRepository;
import safemama.admin.entity.Csps;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ForbiddenAccessException;
import safemama.security.config.AuthenticatedUser;
import safemama.security.entity.Role;
import safemama.suivi.entity.CategorieEcheance;
import safemama.suivi.entity.EcheanceSuivi;
import safemama.suivi.entity.StatutEcheance;
import safemama.suivi.repository.EcheanceSuiviRepository;

@ExtendWith(MockitoExtension.class)
class CalendrierCpnServiceTest {

    @Mock
    private EcheanceSuiviRepository echeanceSuiviRepository;

    @Mock
    private DossierSuiviRepository dossierSuiviRepository;

    @Mock
    private ConsultationRepository consultationRepository;

    @InjectMocks
    private CalendrierCpnService service;

    private DossierSuivi dossier;
    private AuthenticatedUser agent;

    @BeforeEach
    void setUp() {
        Csps csps = Csps.builder()
                .id(10L)
                .nom("CSPS de test")
                .localite("Ouagadougou")
                .build();

        Patiente patiente = Patiente.builder()
                .id(1L)
                .csps(csps)
                .build();

        dossier = DossierSuivi.builder()
                .id(100L)
                .patiente(patiente)
                .typeDateReference(TypeDateReference.DERNIERES_REGLES)
                .dateDernieresRegles(LocalDate.of(2026, 1, 1))
                .build();

        agent = new AuthenticatedUser(
                2L,
                "+22670112233",
                Role.AGENT_SANTE,
                10L,
                "Secteur 1"
        );
    }

    @Test
    void doitGenererLesQuatreEcheancesCpnAvecLesBonnesDates() {
        when(dossierSuiviRepository.findById(100L))
                .thenReturn(Optional.of(dossier));

        when(echeanceSuiviRepository
                .findByDossierIdOrderByDateDebutAsc(100L))
                .thenReturn(List.of());

        when(echeanceSuiviRepository.saveAll(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        List<EcheanceSuivi> resultat =
                service.genererCalendrierParId(100L, agent);

        assertThat(resultat).hasSize(4);

        assertThat(resultat)
                .extracting(EcheanceSuivi::getCode)
                .containsExactly("CPN1", "CPN2", "CPN3", "CPN4");

        assertThat(resultat)
                .extracting(EcheanceSuivi::getCategorie)
                .containsOnly(CategorieEcheance.CPN);

        assertThat(resultat)
                .extracting(EcheanceSuivi::getStatut)
                .containsOnly(StatutEcheance.A_VENIR);

        assertThat(resultat.get(0).getDateDebut())
                .isEqualTo(LocalDate.of(2026, 3, 26));
        assertThat(resultat.get(0).getDateFin())
                .isEqualTo(LocalDate.of(2026, 4, 23));

        assertThat(resultat.get(1).getDateDebut())
                .isEqualTo(LocalDate.of(2026, 5, 21));
        assertThat(resultat.get(1).getDateFin())
                .isEqualTo(LocalDate.of(2026, 6, 18));

        assertThat(resultat.get(2).getDateDebut())
                .isEqualTo(LocalDate.of(2026, 7, 16));
        assertThat(resultat.get(2).getDateFin())
                .isEqualTo(LocalDate.of(2026, 8, 13));

        assertThat(resultat.get(3).getDateDebut())
                .isEqualTo(LocalDate.of(2026, 9, 17));
        assertThat(resultat.get(3).getDateFin())
                .isEqualTo(LocalDate.of(2026, 9, 17));

        verify(echeanceSuiviRepository).saveAll(any());
    }

    @Test
    void doitRefuserUneDeuxiemeGenerationDuCalendrierCpn() {
        EcheanceSuivi existante = EcheanceSuivi.builder()
                .dossier(dossier)
                .categorie(CategorieEcheance.CPN)
                .code("CPN1")
                .dateDebut(LocalDate.of(2026, 3, 26))
                .dateFin(LocalDate.of(2026, 4, 23))
                .statut(StatutEcheance.A_VENIR)
                .build();

        when(dossierSuiviRepository.findById(100L))
                .thenReturn(Optional.of(dossier));

        when(echeanceSuiviRepository
                .findByDossierIdOrderByDateDebutAsc(100L))
                .thenReturn(List.of(existante));

        assertThatThrownBy(
                () -> service.genererCalendrierParId(100L, agent)
        ).isInstanceOf(BusinessException.class);

        verify(echeanceSuiviRepository, never()).saveAll(any());
    }

    @Test
    void doitRefuserLaGenerationSansDateDesDernieresRegles() {
        dossier.setDateDernieresRegles(null);

        assertThatThrownBy(() -> service.genererCalendrier(dossier))
                .isInstanceOf(BusinessException.class);

        verify(echeanceSuiviRepository, never())
                .findByDossierIdOrderByDateDebutAsc(any());
        verify(echeanceSuiviRepository, never()).saveAll(any());
    }

    @Test
    void doitRefuserLaGenerationPourUnDossierBaseSurLaNaissance() {
        dossier.setTypeDateReference(TypeDateReference.NAISSANCE_BEBE);

        assertThatThrownBy(() -> service.genererCalendrier(dossier))
                .isInstanceOf(BusinessException.class);

        verify(echeanceSuiviRepository, never()).saveAll(any());
    }

    @Test
    void doitRefuserLaGenerationParUnAdministrateur() {
        AuthenticatedUser admin = new AuthenticatedUser(
                3L,
                "+22670000001",
                Role.ADMIN,
                null,
                null
        );

        when(dossierSuiviRepository.findById(100L))
                .thenReturn(Optional.of(dossier));

        assertThatThrownBy(
                () -> service.genererCalendrierParId(100L, admin)
        ).isInstanceOf(ForbiddenAccessException.class);

        verify(echeanceSuiviRepository, never()).saveAll(any());
    }

    @Test
    void doitRefuserUnAgentRattacheAUnAutreCsps() {
        AuthenticatedUser autreAgent = new AuthenticatedUser(
                4L,
                "+22670000002",
                Role.AGENT_SANTE,
                20L,
                "Secteur 2"
        );

        when(dossierSuiviRepository.findById(100L))
                .thenReturn(Optional.of(dossier));

        assertThatThrownBy(
                () -> service.genererCalendrierParId(100L, autreAgent)
        ).isInstanceOf(ForbiddenAccessException.class);

        verify(echeanceSuiviRepository, never()).saveAll(any());
    }

    @Test
    void doitAjouterUneCpnSupplementaireValide() {
        LocalDate datePrevue = LocalDate.of(2027, 1, 15);

        when(dossierSuiviRepository.findById(100L))
                .thenReturn(Optional.of(dossier));

        when(echeanceSuiviRepository
                .findByDossierIdAndCode(100L, "CPN5"))
                .thenReturn(Optional.empty());

        when(echeanceSuiviRepository.save(any(EcheanceSuivi.class)))
                .thenAnswer(invocation -> {
                    EcheanceSuivi echeance = invocation.getArgument(0);
                    echeance.setId(501L);
                    return echeance;
                });

        var resultat = service.ajouterCpnSupplementaire(
                100L,
                "CPN5",
                datePrevue,
                agent
        );

        assertThat(resultat.id()).isEqualTo(501L);
        assertThat(resultat.dossierId()).isEqualTo(100L);
        assertThat(resultat.code()).isEqualTo("CPN5");
        assertThat(resultat.categorie()).isEqualTo(CategorieEcheance.CPN);
        assertThat(resultat.dateDebut()).isEqualTo(datePrevue);
        assertThat(resultat.dateFin()).isEqualTo(datePrevue);
        assertThat(resultat.statut()).isEqualTo(StatutEcheance.A_VENIR);

        verify(echeanceSuiviRepository).save(any(EcheanceSuivi.class));
    }

    @Test
    void doitRefuserUnCodeCpnSupplementaireInvalide() {
        when(dossierSuiviRepository.findById(100L))
                .thenReturn(Optional.of(dossier));

        assertThatThrownBy(
                () -> service.ajouterCpnSupplementaire(
                        100L,
                        "CPN9",
                        LocalDate.of(2027, 1, 15),
                        agent
                )
        ).isInstanceOf(BusinessException.class);

        verify(echeanceSuiviRepository, never())
                .save(any(EcheanceSuivi.class));
    }
}
