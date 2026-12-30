package safemama.patiente.dto;

import java.time.Instant;
import java.time.LocalDate;

import safemama.Entity.CanalCommunication;
import safemama.Entity.CanalConsultation;
import safemama.Entity.ProfilAlphabetisation;
import safemama.Entity.StatutMaternite;

/**
 * Réponse de la liste des patientes (GET /api/v1/patientes) — miroir du corps
 * repris côté frontend avec des champs réellement disponibles, rien d'inventé.
 */
public record PatienteListeResponse(
        Long id,
        String nom,
        String prenom,
        Integer age,
        String village,
        String adresse,
        String numeroTelephone,
        ProfilAlphabetisation profilAlphabetisation,
        StatutMaternite statutMaternite,
        CanalCommunication canalCommunicationPrefere,
        CanalConsultation canalConsultation,
        Long cspsId,
        String nomCsps,
        Instant consentementDate,
        Instant createdAt,
        LocalDate derniereConsultationDate,
        int nombreConsultations
) {}
