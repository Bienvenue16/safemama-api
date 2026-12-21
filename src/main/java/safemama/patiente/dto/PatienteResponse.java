package safemama.patiente.dto;

import java.time.Instant;

import safemama.Entity.StatutMaternite;
import safemama.Entity.ProfilAlphabetisation;
import safemama.Entity.CanalCommunication;
import safemama.Entity.CanalConsultation;

public record PatienteResponse(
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
        Instant createdAt
) {
}