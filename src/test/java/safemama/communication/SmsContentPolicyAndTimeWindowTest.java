package safemama.communication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import safemama.common.exception.BusinessException;
import safemama.communication.config.CommunicationProperties;
import safemama.communication.entity.MotifAppel;
import safemama.communication.entity.TypeRappel;
import safemama.communication.exception.ConfidentialiteCommunicationException;
import safemama.communication.service.SmsContentPolicy;
import safemama.communication.service.TimeWindowGuard;

/**
 * Tests unitaires des règles métier critiques du Module 4 :
 * - Conversion GSM-7 stricte et plafond de 160 caractères (PAT-03)
 * - Blocage des informations médicales sensibles (PAT-09 / ENF-15 / ENF-51)
 * - Plages horaires légales 08h-19h (SMS), 09h-18h (Appels) et urgence critique (PAT-03 / PAT-04 / AGT-08)
 */
class SmsContentPolicyAndTimeWindowTest {

    private SmsContentPolicy contentPolicy;
    private TimeWindowGuard timeWindowGuard;

    @BeforeEach
    void setUp() {
        contentPolicy = new SmsContentPolicy();
        CommunicationProperties props = new CommunicationProperties(
                "mock",
                "Africa/Ouagadougou",
                "SafeMama",
                8,
                19,
                9,
                18,
                true,
                3,
                30,
                30,
                "secret",
                new CommunicationProperties.SchedulerProperties(false, 30000, 50),
                null,
                null,
                null
        );
        timeWindowGuard = new TimeWindowGuard(props);
    }

    @Test
    @DisplayName("PAT-03 : normaliserGsm7 supprime les accents Unicode (ê â î ô û ç œ) pour éviter le passage en 70 car.")
    void normaliserGsm7_supprimeAccentsEtCaracteresUnicode() {
        String brut = "Rendez-vous prêt à être confirmé au CSPS Façade — « Apportez le carnet d’accueil » (cœur) 🩺";
        String gsm7 = contentPolicy.normaliserGsm7(brut);

        assertThat(gsm7).isEqualTo("Rendez-vous pret a etre confirme au CSPS Facade - \" Apportez le carnet d'accueil \" (coeur)");
        assertThat(gsm7).doesNotContain("ê", "â", "î", "ô", "û", "ç", "é", "è", "à", "œ", "«", "»", "’");
    }

    @Test
    @DisplayName("PAT-03 : un SMS personnalisé dépassant 160 caractères est rejeté")
    void validerEtNormaliserSms_rejetteMessageSuperieurA160Caracteres() {
        String tropLong = "SafeMama ".repeat(25); // > 160 caractères

        assertThatThrownBy(() -> contentPolicy.validerEtNormaliserSms(tropLong))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("160");
    }

    @Test
    @DisplayName("PAT-03 : le modèle SMS standard reste toujours <= 160 caractères même avec un CSPS très long")
    void construireSmsRendezVous_toujoursInferieurOuEgalA160() {
        String sms = contentPolicy.construireSmsRendezVous(
                "28/12/2026",
                "08h30",
                "CSPS Communautaire de Ouagadougou Arrondissement 5 Secteur 22 Kalgondin Extension",
                "Apportez votre carnet bleu de suivi maternel, votre carte de vaccination et votre pièce d'identité"
        );

        assertThat(sms.length()).isLessThanOrEqualTo(160);
        assertThat(sms).startsWith("SafeMama:");
        assertThat(sms).doesNotContain("é", "è", "ê", "ç", "à", "î");
    }

    @Test
    @DisplayName("PAT-09 : toute mention médicale sensible (saignement, VIH, diagnostic...) est strictement bloquée")
    void verifierConfidentialite_bloqueTermesMedicauxSensibles() {
        assertThatThrownBy(() -> contentPolicy.validerEtNormaliserSms(
                "SafeMama: Venez vite suite à votre perte de sang signalée"
        )).isInstanceOf(ConfidentialiteCommunicationException.class);

        assertThatThrownBy(() -> contentPolicy.validerEtNormaliserSms(
                "SafeMama: Résultat positif au test VIH au CSPS"
        )).isInstanceOf(ConfidentialiteCommunicationException.class);

        assertThatThrownBy(() -> contentPolicy.validerEtNormaliserSms(
                "SafeMama: Suivi de pré-éclampsie demain à 9h"
        )).isInstanceOf(ConfidentialiteCommunicationException.class);
    }

    @Test
    @DisplayName("PAT-09 : le script d'alerte critique ne contient aucun symptôme ni diagnostic")
    void construireScriptAlerteCritique_respecteConfidentialite() {
        String script = contentPolicy.construireScriptAlerteCritique("CSPS Kalgondin");

        assertThat(script).contains("CSPS Kalgondin");
        // Ne doit lever aucune exception de confidentialité
        contentPolicy.verifierConfidentialite(script);
    }

    @Test
    @DisplayName("PAT-03 : fenêtre SMS 08h00-19h00 (Africa/Ouagadougou = UTC+0) et report au prochain créneau")
    void timeWindowGuard_sms08h19h() {
        // 07h30 UTC (= 07h30 Ouagadougou) -> hors plage -> report à 08h00 le même jour
        Instant tot = Instant.parse("2026-12-28T07:30:00Z");
        assertThat(timeWindowGuard.estDansPlageAutorisee(TypeRappel.SMS, null, tot)).isFalse();
        assertThat(timeWindowGuard.calculerProchainCreneauAutorise(TypeRappel.SMS, null, tot))
                .isEqualTo(Instant.parse("2026-12-28T08:00:00Z"));

        // 08h00 et 18h59 -> dans la plage
        assertThat(timeWindowGuard.estDansPlageAutorisee(TypeRappel.SMS, null, Instant.parse("2026-12-28T08:00:00Z")))
                .isTrue();
        assertThat(timeWindowGuard.estDansPlageAutorisee(TypeRappel.SMS, null, Instant.parse("2026-12-28T18:59:00Z")))
                .isTrue();

        // 19h00 -> hors plage -> report au lendemain 08h00
        Instant soir = Instant.parse("2026-12-28T19:00:00Z");
        assertThat(timeWindowGuard.estDansPlageAutorisee(TypeRappel.SMS, null, soir)).isFalse();
        assertThat(timeWindowGuard.calculerProchainCreneauAutorise(TypeRappel.SMS, null, soir))
                .isEqualTo(Instant.parse("2026-12-29T08:00:00Z"));
    }

    @Test
    @DisplayName("PAT-04 / AGT-08 : fenêtre Appel 09h00-18h00 et dérogation immédiate pour alerte critique")
    void timeWindowGuard_appel09h18hEtAlerteCritique() {
        // 08h30 : autorisé pour SMS mais interdit pour appel vocal de confirmation -> report à 09h00
        Instant matin = Instant.parse("2026-12-28T08:30:00Z");
        assertThat(timeWindowGuard.estDansPlageAutorisee(TypeRappel.APPEL_VOCAL, MotifAppel.CONFIRMATION_RDV, matin))
                .isFalse();
        assertThat(timeWindowGuard.calculerProchainCreneauAutorise(TypeRappel.APPEL_VOCAL, MotifAppel.CONFIRMATION_RDV, matin))
                .isEqualTo(Instant.parse("2026-12-28T09:00:00Z"));

        // 18h00 : fermé pour appel vocal -> report au lendemain 09h00
        Instant finJournee = Instant.parse("2026-12-28T18:00:00Z");
        assertThat(timeWindowGuard.estDansPlageAutorisee(TypeRappel.APPEL_VOCAL, MotifAppel.CONFIRMATION_RDV, finJournee))
                .isFalse();
        assertThat(timeWindowGuard.calculerProchainCreneauAutorise(TypeRappel.APPEL_VOCAL, MotifAppel.CONFIRMATION_RDV, finJournee))
                .isEqualTo(Instant.parse("2026-12-29T09:00:00Z"));

        // 22h30 : une alerte médicale critique (Module 5) passe immédiatement sans attendre le lendemain
        Instant nuit = Instant.parse("2026-12-28T22:30:00Z");
        assertThat(timeWindowGuard.estDansPlageAutorisee(TypeRappel.APPEL_VOCAL, MotifAppel.ALERTE_CRITIQUE, nuit))
                .isTrue();
    }
}
