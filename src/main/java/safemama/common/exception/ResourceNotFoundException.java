package safemama.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Levée lorsqu'une ressource demandée (utilisateur, CSPS, dossier, etc.) est introuvable.
 */
public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", message);
    }
}