package de.kirchrath.andy.oauthapp.inbound;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import de.kirchrath.andy.oauthapp.exception.OAuthApplicationForbiddenException;
import de.kirchrath.andy.oauthapp.exception.OAuthApplicationNotFoundException;

/** The statuses are not declared per annotation, otherwise springdoc would add them to every operation. */
@RestControllerAdvice(assignableTypes = OAuthApplicationController.class)
public class OAuthApplicationExceptionHandler {

    @ExceptionHandler(OAuthApplicationForbiddenException.class)
    public ResponseEntity<Void> handleForbidden() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }

    @ExceptionHandler(OAuthApplicationNotFoundException.class)
    public ResponseEntity<Void> handleNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }
}
