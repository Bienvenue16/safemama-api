package safemama.chatbot.exception;

import org.springframework.http.HttpStatus;
import safemama.common.exception.ApiException;

public class QuestionInvalideException extends ApiException {

    public QuestionInvalideException(String message) {
        super(HttpStatus.BAD_REQUEST, "QUESTION_INVALIDE", message);
    }
}
