package de.kirchrath.andy.ask.inbound;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import de.kirchrath.andy.ask.exception.AskConversationNotFoundException;
import de.kirchrath.andy.ask.exception.AskNotConfiguredException;

/** The statuses are not declared per annotation, otherwise springdoc would add them to every operation. */
@RestControllerAdvice(assignableTypes = AskController.class)
public class AskExceptionHandler {

    @ExceptionHandler(AskConversationNotFoundException.class)
    public ResponseEntity<Void> handleNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @ExceptionHandler(AskNotConfiguredException.class)
    public ResponseEntity<Void> handleNotConfigured() {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }
}
