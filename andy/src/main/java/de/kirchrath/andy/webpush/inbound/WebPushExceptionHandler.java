package de.kirchrath.andy.webpush.inbound;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import de.kirchrath.andy.platform.api.ServerEdition;
import de.kirchrath.andy.webpush.exception.InvalidWebPushSubscriptionException;

/** The statuses are not declared per annotation, otherwise springdoc would add them to every operation. */
@RestControllerAdvice(assignableTypes = WebPushController.class)
@ServerEdition
public class WebPushExceptionHandler {

    @ExceptionHandler(InvalidWebPushSubscriptionException.class)
    public ResponseEntity<Void> handleInvalid() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
    }
}
