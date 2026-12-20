package safemama.security.exception;

import org.springframework.http.HttpStatus;

import safemama.common.exception.ApiException;

/**
 * Levée lorsqu'un compte est temporairement verrouillé après trop d'échecs de connexion.
 */
public class AccountLockedException extends ApiException {

    public AccountLockedException(String message) {
        super(HttpStatus.TOO_MANY_REQUESTS, "ACCOUNT_LOCKED", message);
    }
}