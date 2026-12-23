
package safemama.suivi.service;

import static org.assertj.core.api.Assertions.assertThat;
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
import safemama.Entity.TypeConsultation;
import safemama.Entity.TypeDateReference;
import safemama.Repository.ConsultationRepository;
import safemama.Repository.DossierSuiviRepository;
import safemama.suivi.entity.CategorieEcheance;
import safemama.suivi.entity.EcheanceSuivi;
import safemama.suivi.entity.StatutEcheance;
import safemama.suivi.repository.EcheanceSuiviRepository;

@ExtendWith(MockitoExtension.class)
class CalendrierCpnRecalculTest {

    @Mock
    private EcheanceSuiviRepository echeanceSuiviRepository;

    @Mock
    private DossierSuiviRepository dossierSuiviRepository;

    @Mock
    private ConsultationRepository consultationRepository;

    @InjectMocks
    private CalendrierCpnService service;

    private DossierSuivi dossier;

    @BeforeEach
    void setUp() {
        dossier = DossierSuivi.builder()
                .id(100L)
                .typeDateReference(TypeDateReference.DERNIERES_REGLES)
                .dateDernieresRegles(LocalDate.of(2026, 2, 1))
                .build();

        when(consultationRepository
                .findByDossierIdOrderByDateConsultationDesc(100L))
                .thenReturn(List.of());

        when(echeanceSuiviRepository.save(any(EcheanceSuivi.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void doitRecalculerLesDatesDuneEcheanceAVenir() {
        EcheanceSuivi cpn1 = EcheanceSuivi.builder()
                .id(1L)
                .dossier(dossier)
                .categorie(CategorieEcheance.CPN)
                .code("CPN1")
                .dateDebut(LocalDate.of(2026, 1, 1))
                .dateFin(LocalDate.of(2026, 1, 29))
                .statut(StatutEcheance.A_VENIR)
                .build();

        when(echeanceSuiviRepository.findByDossierIdAndCode(100L, "CPN1"))
                .thenReturn(Optional.of(cpn1));

        when(echeanceSuiviRepository.findByDossierIdAndCode(100L, "CPN2"))
                .thenReturn(Optional.empty());

        when(echeanceSuiviRepository.findByDossierIdAndCode(100L, "CPN3"))
                .thenReturn(Optional.empty());

        when(echeanceSuiviRepository.findByDossierIdAndCode(100L, "CPN4"))
                .thenReturn(Optional.empty());

        List<EcheanceSuivi> resultat =
                service.recalculerCalendrier(dossier);

        assertThat(resultat).hasSize(4);
        assertThat(cpn1.getDateDebut())
                .isEqualTo(LocalDate.of(2026, 4, 26));
        assertThat(cpn1.getDateFin())
                .isEqualTo(LocalDate.of(2026, 5, 24));
        assertThat(cpn1.getStatut()).isEqualTo(StatutEcheance.A_VENIR);
        assertThat(cpn1.getDateRealisation()).isNull();

        verify(echeanceSuiviRepository, times(4))
                .save(any(EcheanceSuivi.class));
    }

    @Test
    void doitConserverUneEcheanceDejaRealisee() {
        LocalDate dateRealisation = LocalDate.of(2026, 4, 15);

        EcheanceSuivi cpn1 = EcheanceSuivi.builder()
                .id(1L)
                .dossier(dossier)
                .categorie(CategorieEcheance.CPN)
                .code("CPN1")
                .dateDebut(LocalDate.of(2026, 3, 1))
                .dateFin(LocalDate.of(2026, 3, 29))
                .statut(StatutEcheance.REALISEE)
                .dateRealisation(dateRealisation)
                .build();

        when(echeanceSuiviRepository.findByDossierIdAndCode(100L, "CPN1"))
                .thenReturn(Optional.of(cpn1));

        when(echeanceSuiviRepository.findByDossierIdAndCode(100L, "CPN2"))
                .thenReturn(Optional.empty());

        when(echeanceSuiviRepository.findByDossierIdAndCode(100L, "CPN3"))
                .thenReturn(Optional.empty());

        when(echeanceSuiviRepository.findByDossierIdAndCode(100L, "CPN4"))
                .thenReturn(Optional.empty());

        service.recalculerCalendrier(dossier);

        assertThat(cpn1.getDateDebut()).isEqualTo(LocalDate.of(2026, 3, 1));
        assertThat(cpn1.getDateFin()).isEqualTo(LocalDate.of(2026, 3, 29));
        assertThat(cpn1.getStatut()).isEqualTo(StatutEcheance.REALISEE);
        assertThat(cpn1.getDateRealisation()).isEqualTo(dateRealisation);
    }

    @Test
    void doitConserverUneEcheanceAnnulee() {
        EcheanceSuivi cpn1 = EcheanceSuivi.builder()
                .id(1L)
                .dossier(dossier)
                .categorie(CategorieEcheance.CPN)
                .code("CPN1")
                .dateDebut(LocalDate.of(2026, 3, 1))
                .dateFin(LocalDate.of(2026, 3, 29))
                .statut(StatutEcheance.ANNULEE)
                .build();

        when(echeanceSuiviRepository.findByDossierIdAndCode(100L, "CPN1"))
                .thenReturn(Optional.of(cpn1));

        when(echeanceSuiviRepository.findByDossierIdAndCode(100L, "CPN2"))
                .thenReturn(Optional.empty());

        when(echeanceSuiviRepository.findByDossierIdAndCode(100L, "CPN3"))
                .thenReturn(Optional.empty());

        when(echeanceSuiviRepository.findByDossierIdAndCode(100L, "CPN4"))
                .thenReturn(Optional.empty());

        service.recalculerCalendrier(dossier);

        assertThat(cpn1.getDateDebut()).isEqualTo(LocalDate.of(2026, 3, 1));
        assertThat(cpn1.getDateFin()).isEqualTo(LocalDate.of(2026, 3, 29));
        assertThat(cpn1.getStatut()).isEqualTo(StatutEcheance.ANNULEE);
    }

    @Test
    void doitReconnaîtreUneAncienneConsultationCpnNonLiee() {
        LocalDate ancienneDateDebut = LocalDate.of(2026, 3, 1);
        LocalDate ancienneDateFin = LocalDate.of(2026, 3, 29);
        LocalDate dateConsultation = LocalDate.of(2026, 3, 15);

        EcheanceSuivi cpn1 = EcheanceSuivi.builder()
                .id(1L)
                .dossier(dossier)
                .categorie(CategorieEcheance.CPN)
                .code("CPN1")
                .dateDebut(ancienneDateDebut)
                .dateFin(ancienneDateFin)
                .statut(StatutEcheance.A_VENIR)
                .build();

        Consultation ancienneConsultation = Consultation.builder()
                .dossier(dossier)
                .echeance(null)
                .typeConsultation(TypeConsultation.CPN)
                .dateConsultation(dateConsultation)
                .build();

        when(consultationRepository
                .findByDossierIdOrderByDateConsultationDesc(100L))
                .thenReturn(List.of(ancienneConsultation));

        when(echeanceSuiviRepository.findByDossierIdAndCode(100L, "CPN1"))
                .thenReturn(Optional.of(cpn1));

        when(echeanceSuiviRepository.findByDossierIdAndCode(100L, "CPN2"))
                .thenReturn(Optional.empty());

        when(echeanceSuiviRepository.findByDossierIdAndCode(100L, "CPN3"))
                .thenReturn(Optional.empty());

        when(echeanceSuiviRepository.findByDossierIdAndCode(100L, "CPN4"))
                .thenReturn(Optional.empty());

        service.recalculerCalendrier(dossier);

        assertThat(cpn1.getStatut()).isEqualTo(StatutEcheance.REALISEE);
        assertThat(cpn1.getDateRealisation()).isEqualTo(dateConsultation);
        assertThat(cpn1.getDateDebut()).isEqualTo(ancienneDateDebut);
        assertThat(cpn1.getDateFin()).isEqualTo(ancienneDateFin);
    }
}
