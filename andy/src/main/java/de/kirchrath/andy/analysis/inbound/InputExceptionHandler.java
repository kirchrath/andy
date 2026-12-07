package de.kirchrath.andy.analysis.inbound;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import de.kirchrath.andy.analysis.exception.InputNotFailedException;
import de.kirchrath.andy.analysis.exception.InputNotFoundException;
import de.kirchrath.andy.platform.api.ProjectUnavailableException;

/** The statuses are not declared per annotation, otherwise springdoc would add them to every operation. */
@RestControllerAdvice(assignableTypes = InputController.class)
public class InputExceptionHandler {

    @ExceptionHandler(InputNotFoundException.class)
    public ResponseEntity<Void> handleNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @ExceptionHandler(ProjectUnavailableException.class)
    public ResponseEntity<Void> handleUnavailableProject() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
    }

    @ExceptionHandler(InputNotFailedException.class)
    public ResponseEntity<Void> handleNotFailed() {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }
}
