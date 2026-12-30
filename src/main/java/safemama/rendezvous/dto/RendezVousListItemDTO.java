package safemama.rendezvous.dto;

import java.time.LocalDateTime;

import safemama.rendezvous.entity.StatutContact;
import safemama.rendezvous.entity.StatutConfirmation;
import safemama.rendezvous.entity.TypeRendezVous;

/**
 * Miroir "lecture seule" d'un rendez-vous pour l'espace agent de santé.
 * <p>Tous les champs viennent de la base — aucun n'est inventé.</p>
 */
public record RendezVousListItemDTO(
        Long id,
        Long patienteId,
        String patientePrenom,
        String patienteNom,
        TypeRendezVous typeRendezVous,
        String typeVaccin,
        LocalDateTime dateHeurePrevue,
        StatutContact statutContact,
        StatutConfirmation statutConfirmation,
        LocalDateTime dateConfirmation,
        LocalDateTime dateRattrapageProposee,
        boolean alerteImmunite,
        boolean transmisAsc,
        LocalDateTime dateTransmissionAsc
) {}
