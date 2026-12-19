package safemama.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Classe mère abstraite de toutes les exceptions métier de l'API SafeMama.AI.
 * Chaque sous-classe définit son statut HTTP et son code métier stable.
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;

    protected ApiException(HttpStatus status, String errorCode, String message) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getErrorCode() {
        return errorCode;
    }
}