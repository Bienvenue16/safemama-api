package safemama.chatbot.exception;

import org.springframework.http.HttpStatus;
import safemama.common.exception.ApiException;

public class AccesSessionRefuseException extends ApiException {

    public AccesSessionRefuseException(String message) {
        super(HttpStatus.FORBIDDEN, "ACCES_SESSION_REFUSE", message);
    }
}
