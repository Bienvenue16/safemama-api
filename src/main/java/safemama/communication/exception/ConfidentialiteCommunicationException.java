package safemama.communication.exception;

import org.springframework.http.HttpStatus;

import safemama.common.exception.ApiException;

/**
 * Levée lorsqu'un message SMS ou script vocal tente d'inclure une donnée médicale sensible
 * (symptôme, diagnostic, résultat), en violation de PAT-09 / ENF-15 / ENF-51.
 */
public class ConfidentialiteCommunicationException extends ApiException {

    public ConfidentialiteCommunicationException(String message) {
        super(HttpStatus.BAD_REQUEST, "CONFIDENTIALITE_COMMUNICATION_VIOLATION", message);
    }
}
