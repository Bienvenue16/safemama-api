package safemama.communication.dto;

import java.time.Instant;

import safemama.communication.entity.FournisseurCommunication;
import safemama.communication.entity.MotifAppel;
import safemama.communication.entity.ResultatAppel;
import safemama.communication.entity.StatutExecutionRappel;
import safemama.communication.entity.TypeDestinataire;
import safemama.communication.entity.TypeRappel;

/**
 * Représentation API complète d'un rappel (MessageSms ou AppelVocal).
 */
public record RappelResponse(
        Long id,
        TypeRappel typeRappel,
        Long rendezVousId,
        Long patienteId,
        Long cspsId,
        Long rappelParentId,
        TypeDestinataire typeDestinataire,
        String destinataireNom,
        String destinataireTelephone,
        Instant dateProgrammation,
        Instant dateDeclenchement,
        StatutExecutionRappel statutExecution,
        FournisseurCommunication fournisseurUtilise,
        boolean basculementSecours,
        String referenceExterne,
        int nombreTentatives,
        int maxTentatives,
        Instant prochaineTentative,
        String derniereErreur,
        // Spécifique SMS
        String expediteur,
        String contenuSms,
        // Spécifique AppelVocal
        MotifAppel motifAppel,
        String scriptVocal,
        ResultatAppel resultatAppel,
        String toucheDtmf,
        String accompagnantNom,
        String accompagnantTelephone,
        boolean escaladeEffectuee,
        Instant createdAt
) {
}
