package safemama.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Levée lorsqu'une règle métier n'est pas respectée (ex. action impossible dans l'état actuel).
 */
public class BusinessException extends ApiException {

    public BusinessException(String message) {
        super(HttpStatus.BAD_REQUEST, "BUSINESS_ERROR", message);
    }
}