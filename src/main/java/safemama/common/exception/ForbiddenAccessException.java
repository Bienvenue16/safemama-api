package safemama.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Levée lorsqu'un utilisateur authentifié tente d'accéder à une ressource hors de son périmètre autorisé.
 */
public class ForbiddenAccessException extends ApiException {

    public ForbiddenAccessException(String message) {
        super(HttpStatus.FORBIDDEN, "ACCESS_DENIED", message);
    }
}