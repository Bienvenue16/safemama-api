package safemama.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Levée lors d'un conflit d'unicité ou d'état (ex. numéro déjà utilisé, doublon de CSPS).
 */
public class ConflictException extends ApiException {

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, "CONFLICT", message);
    }
}