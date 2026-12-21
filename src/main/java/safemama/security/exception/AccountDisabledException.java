package safemama.security.exception;

import org.springframework.http.HttpStatus;

import safemama.common.exception.ApiException;

/**
 * Levée lorsqu'un utilisateur dont le compte a été désactivé tente de se connecter (AGT-01 / ADM-02).
 */
public class AccountDisabledException extends ApiException {

    public AccountDisabledException() {
        super(HttpStatus.FORBIDDEN, "ACCOUNT_DISABLED", "Compte désactivé, contactez l'administrateur");
    }
}