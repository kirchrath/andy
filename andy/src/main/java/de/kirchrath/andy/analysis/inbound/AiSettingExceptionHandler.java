package de.kirchrath.andy.analysis.inbound;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import de.kirchrath.andy.analysis.exception.AiSettingForbiddenException;
import de.kirchrath.andy.analysis.exception.AiSettingNotFoundException;
import de.kirchrath.andy.analysis.exception.InvalidBaseUrlException;

/** The statuses are not declared per annotation, otherwise springdoc would add them to every operation. */
@RestControllerAdvice(assignableTypes = AiSettingController.class)
public class AiSettingExceptionHandler {

    @ExceptionHandler(AiSettingForbiddenException.class)
    public ResponseEntity<Void> handleForbidden() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }

    @ExceptionHandler(AiSettingNotFoundException.class)
    public ResponseEntity<Void> handleNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @ExceptionHandler(InvalidBaseUrlException.class)
    public ResponseEntity<Void> handleInvalidBaseUrl() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
    }
}
