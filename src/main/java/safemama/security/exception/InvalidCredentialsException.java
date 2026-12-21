package safemama.security.exception;

import org.springframework.http.HttpStatus;

import safemama.common.exception.ApiException;

/**
 * Levée lors d'une tentative de connexion avec identifiant ou mot de passe incorrect.
 * Le message reste volontairement neutre pour éviter l'énumération de comptes.
 */
public class InvalidCredentialsException extends ApiException {

    public InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Numéro ou mot de passe incorrect");
    }
}