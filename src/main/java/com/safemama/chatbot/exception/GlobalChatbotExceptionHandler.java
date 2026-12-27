package com.safemama.chatbot.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.Map;

@RestControllerAdvice(basePackages = "com.safemama.chatbot")
public class GlobalChatbotExceptionHandler {

    @ExceptionHandler(QuestionInvalideException.class)
    public ResponseEntity<Map<String, Object>> handleQuestionInvalide(QuestionInvalideException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of(
                "timestamp", LocalDateTime.now().toString(),
                "status", HttpStatus.BAD_REQUEST.value(),
                "error", "Question invalide",
                "message", ex.getMessage()
        ));
    }

    @ExceptionHandler({AccesSessionRefuseException.class, AccessDeniedException.class})
    public ResponseEntity<Map<String, Object>> handleAccessDenied(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                "timestamp", LocalDateTime.now().toString(),
                "status", HttpStatus.FORBIDDEN.value(),
                "error", "Accès refusé",
                "message", ex.getMessage()
        ));
    }
}
