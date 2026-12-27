package safemama.communication.mapper;

import org.hibernate.Hibernate;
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
        Rappel concrete = (Rappel) Hibernate.unproxy(rappel);

        Long parentId = concrete.getRappelParent() != null ? concrete.getRappelParent().getId() : null;

        String expediteur = null;
        String contenuSms = null;
        if (concrete instanceof MessageSms sms) {
            expediteur = sms.getExpediteur();
            contenuSms = sms.getContenu();
        }

        if (concrete instanceof AppelVocal appel) {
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
                concrete.getId(),
                concrete.getTypeRappel(),
                concrete.getRendezVousId(),
                concrete.getPatienteId(),
                concrete.getCspsId(),
                parentId,
                concrete.getTypeDestinataire(),
                concrete.getDestinataireNom(),
                concrete.getDestinataireTelephone(),
                concrete.getDateProgrammation(),
                concrete.getDateDeclenchement(),
                concrete.getStatutExecution(),
                concrete.getFournisseurUtilise(),
                concrete.isBasculementSecours(),
                concrete.getReferenceExterne(),
                concrete.getNombreTentatives(),
                concrete.getMaxTentatives(),
                concrete.getProchaineTentative(),
                concrete.getDerniereErreur(),
                expediteur,
                contenuSms,
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                concrete.getCreatedAt()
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
