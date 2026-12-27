package safemama.communication.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import org.springframework.stereotype.Component;

import safemama.communication.config.CommunicationProperties;
import safemama.communication.entity.MotifAppel;
import safemama.communication.entity.TypeRappel;

/**
 * Garde des plages horaires légales et respectueuses des familles (PAT-03 / PAT-04 / ACC-01 / AGT-08) :
 * - SMS : entre 08h00 et 19h00 (heure locale Africa/Ouagadougou).
 * - Appels vocaux : entre 09h00 et 18h00 (heure locale Africa/Ouagadougou).
 * - Exception vitale configurable : un appel d'alerte critique (Module 5) peut partir immédiatement.
 */
@Component
public class TimeWindowGuard {

    private final CommunicationProperties properties;

    public TimeWindowGuard(CommunicationProperties properties) {
        this.properties = properties;
    }

    public ZoneId getZoneId() {
        return ZoneId.of(properties.effectiveTimezone());
    }

    /**
     * Vérifie si un instant donné tombe dans la fenêtre autorisée pour le type de rappel et le motif.
     */
    public boolean estDansPlageAutorisee(TypeRappel typeRappel, MotifAppel motifAppel, Instant instant) {
        if (typeRappel == TypeRappel.APPEL_VOCAL
                && motifAppel == MotifAppel.ALERTE_CRITIQUE
                && properties.criticalAlertBypassWindow()) {
            return true;
        }
        ZonedDateTime localDateTime = instant.atZone(getZoneId());
        LocalTime heure = localDateTime.toLocalTime();
        LocalTime debut = getHeureDebut(typeRappel);
        LocalTime fin = getHeureFin(typeRappel);
        return !heure.isBefore(debut) && heure.isBefore(fin);
    }

    /**
     * Si l'instant souhaité est hors plage horaire, renvoie le prochain créneau autorisé
     * (même jour à l'ouverture si trop tôt, lendemain à l'ouverture si trop tard).
     */
    public Instant calculerProchainCreneauAutorise(TypeRappel typeRappel, MotifAppel motifAppel, Instant instant) {
        if (estDansPlageAutorisee(typeRappel, motifAppel, instant)) {
            return instant;
        }

        ZoneId zone = getZoneId();
        ZonedDateTime localDateTime = instant.atZone(zone);
        LocalDate date = localDateTime.toLocalDate();
        LocalTime heure = localDateTime.toLocalTime();
        LocalTime debut = getHeureDebut(typeRappel);

        if (heure.isBefore(debut)) {
            // Avant l'ouverture : report au début de la fenêtre du même jour
            return ZonedDateTime.of(date, debut, zone).toInstant();
        }
        // Après la fermeture : report au début de la fenêtre du lendemain
        return ZonedDateTime.of(date.plusDays(1), debut, zone).toInstant();
    }

    private LocalTime getHeureDebut(TypeRappel typeRappel) {
        int heure = (typeRappel == TypeRappel.SMS)
                ? (properties.smsWindowStartHour() > 0 ? properties.smsWindowStartHour() : 8)
                : (properties.voiceWindowStartHour() > 0 ? properties.voiceWindowStartHour() : 9);
        return LocalTime.of(heure, 0);
    }

    private LocalTime getHeureFin(TypeRappel typeRappel) {
        int heure = (typeRappel == TypeRappel.SMS)
                ? (properties.smsWindowEndHour() > 0 ? properties.smsWindowEndHour() : 19)
                : (properties.voiceWindowEndHour() > 0 ? properties.voiceWindowEndHour() : 18);
        return LocalTime.of(heure, 0);
    }
}
