
package safemama.suivi.service;

import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import safemama.Entity.Nourrisson;
import safemama.common.exception.BusinessException;
import safemama.suivi.entity.CategorieEcheance;
import safemama.suivi.entity.EcheanceSuivi;
import safemama.suivi.entity.StatutEcheance;
import safemama.suivi.repository.EcheanceSuiviRepository;

@Service
@RequiredArgsConstructor
public class CalendrierPevService {

    private final EcheanceSuiviRepository echeanceSuiviRepository;

    @Transactional
    public void genererCalendrier(Nourrisson nourrisson) {

        if (nourrisson == null || nourrisson.getId() == null) {
            throw new BusinessException(
                    "Le nourrisson doit être enregistré avant la génération du calendrier PEV."
            );
        }

        LocalDate naissance = nourrisson.getDateNaissance();

        if (naissance == null || naissance.isAfter(LocalDate.now())) {
            throw new BusinessException(
                    "La date de naissance du nourrisson est invalide."
            );
        }

        // Naissance
        ajouterEcheance(nourrisson, "VPO0", naissance, naissance);
        ajouterEcheance(nourrisson, "BCG", naissance, naissance);

        // 2 mois
        LocalDate deuxMois = naissance.plusMonths(2);
        ajouterEcheance(nourrisson, "DTC_HepB_Hib1", deuxMois, deuxMois);
        ajouterEcheance(nourrisson, "VPO1", deuxMois, deuxMois);
        ajouterEcheance(nourrisson, "Pneumo1", deuxMois, deuxMois);
        ajouterEcheance(nourrisson, "Rota1", deuxMois, deuxMois);

        // 3 mois
        LocalDate troisMois = naissance.plusMonths(3);
        ajouterEcheance(nourrisson, "DTC_HepB_Hib2", troisMois, troisMois);
        ajouterEcheance(nourrisson, "VPO2", troisMois, troisMois);
        ajouterEcheance(nourrisson, "Pneumo2", troisMois, troisMois);
        ajouterEcheance(nourrisson, "Rota2", troisMois, troisMois);

        // 4 mois
        LocalDate quatreMois = naissance.plusMonths(4);
        ajouterEcheance(nourrisson, "DTC_HepB_Hib3", quatreMois, quatreMois);
        ajouterEcheance(nourrisson, "VPO3", quatreMois, quatreMois);
        ajouterEcheance(nourrisson, "Pneumo3", quatreMois, quatreMois);
        ajouterEcheance(nourrisson, "Rota3", quatreMois, quatreMois);
        ajouterEcheance(nourrisson, "VPI", quatreMois, quatreMois);

        // 9 mois
        LocalDate neufMois = naissance.plusMonths(9);
        ajouterEcheance(nourrisson, "RR1", neufMois, neufMois);
        ajouterEcheance(nourrisson, "FIEVRE_JAUNE", neufMois, neufMois);

        // Entre 15 et 18 mois
        ajouterEcheance(
                nourrisson,
                "RR2",
                naissance.plusMonths(15),
                naissance.plusMonths(18)
        );
    }

    private void ajouterEcheance(
            Nourrisson nourrisson,
            String code,
            LocalDate dateDebut,
            LocalDate dateFin) {

        boolean existe = echeanceSuiviRepository
                .findByNourrissonIdAndCode(nourrisson.getId(), code)
                .isPresent();

        if (existe) {
            return;
        }

        EcheanceSuivi echeance = EcheanceSuivi.builder()
                .nourrisson(nourrisson)
                .categorie(CategorieEcheance.PEV)
                .code(code)
                .dateDebut(dateDebut)
                .dateFin(dateFin)
                .statut(StatutEcheance.A_VENIR)
                .build();

        echeanceSuiviRepository.save(echeance);
    }
}
