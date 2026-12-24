package safemama.communication.mapper;

import org.springframework.stereotype.Component;

import safemama.communication.dto.RappelResponse;
import safemama.communication.dto.SuiviCommunicationsAdminResponse;
import safemama.communication.entity.AppelVocal;
import safemama.communication.entity.IncidentFournisseur;
import safemama.communication.entity.MessageSms;
import safemama.communication.entity.Rappel;

/**
 * Convertit les entités JPA du module Communication (Rappel, MessageSms, AppelVocal, IncidentFournisseur)
 * vers leurs DTOs de réponse API.
 */
@Component
public class RappelMapper {

    public RappelResponse toResponse(Rappel rappel) {
        if (rappel == null) {
            return null;
        }

        Long parentId = rappel.getRappelParent() != null ? rappel.getRappelParent().getId() : null;

        String expediteur = null;
        String contenuSms = null;
        if (rappel instanceof MessageSms sms) {
            expediteur = sms.getExpediteur();
            contenuSms = sms.getContenu();
        }

        if (rappel instanceof AppelVocal appel) {
            return new RappelResponse(
                    appel.getId(),
                    appel.getTypeRappel(),
                    appel.getRendezVousId(),
                    appel.getPatienteId(),
                    appel.getCspsId(),
                    parentId,
                    appel.getTypeDestinataire(),
                    appel.getDestinataireNom(),
                    appel.getDestinataireTelephone(),
                    appel.getDateProgrammation(),
                    appel.getDateDeclenchement(),
                    appel.getStatutExecution(),
                    appel.getFournisseurUtilise(),
                    appel.isBasculementSecours(),
                    appel.getReferenceExterne(),
                    appel.getNombreTentatives(),
                    appel.getMaxTentatives(),
                    appel.getProchaineTentative(),
                    appel.getDerniereErreur(),
                    null,
                    null,
                    appel.getMotifAppel(),
                    appel.getScriptVocal(),
                    appel.getResultatAppel(),
                    appel.getToucheDtmf(),
                    appel.getAccompagnantNom(),
                    appel.getAccompagnantTelephone(),
                    appel.isEscaladeEffectuee(),
                    appel.getCreatedAt()
            );
        }

        return new RappelResponse(
                rappel.getId(),
                rappel.getTypeRappel(),
                rappel.getRendezVousId(),
                rappel.getPatienteId(),
                rappel.getCspsId(),
                parentId,
                rappel.getTypeDestinataire(),
                rappel.getDestinataireNom(),
                rappel.getDestinataireTelephone(),
                rappel.getDateProgrammation(),
                rappel.getDateDeclenchement(),
                rappel.getStatutExecution(),
                rappel.getFournisseurUtilise(),
                rappel.isBasculementSecours(),
                rappel.getReferenceExterne(),
                rappel.getNombreTentatives(),
                rappel.getMaxTentatives(),
                rappel.getProchaineTentative(),
                rappel.getDerniereErreur(),
                expediteur,
                contenuSms,
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                rappel.getCreatedAt()
        );
    }

    public SuiviCommunicationsAdminResponse.IncidentFournisseurResponse toIncidentResponse(IncidentFournisseur incident) {
        return new SuiviCommunicationsAdminResponse.IncidentFournisseurResponse(
                incident.getId(),
                incident.getFournisseurPrincipal(),
                incident.getFournisseurSecours(),
                incident.getRappelId(),
                incident.isBasculementReussi(),
                incident.getMessageErreur(),
                incident.isResolu(),
                incident.getDateIncident(),
                incident.getDateResolution()
        );
    }
}
