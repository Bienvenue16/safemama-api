package safemama.communication.dto;

/**
 * Retour d'un appel vocal (touche DTMF Plivo ou constat d'absence de réponse — PAT-04 / ACC-01).
 * - toucheDtmf = "1" -> présence confirmée
 * - toucheDtmf = "2" -> patiente indique ne pas pouvoir venir
 * - repondu = false  -> non répondu (nouvelle tentative puis escalade accompagnant)
 */
public record RetourAppelVocalRequest(
        String referenceExterne,
        String toucheDtmf,
        Boolean repondu
) {
}
