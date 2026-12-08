package de.kirchrath.andy.source.inbound;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import de.kirchrath.andy.source.exception.InvalidSourceException;
import de.kirchrath.andy.source.exception.InvalidSourceHostException;
import de.kirchrath.andy.source.exception.SourceNotFoundException;
import de.kirchrath.andy.source.exception.SourceVersionConflictException;

/** The statuses are not declared per annotation, otherwise springdoc would add them to every operation. */
@RestControllerAdvice(assignableTypes = SourceController.class)
public class SourceExceptionHandler {

    @ExceptionHandler(SourceNotFoundException.class)
    public ResponseEntity<Void> handleNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @ExceptionHandler({InvalidSourceHostException.class, InvalidSourceException.class})
    public ResponseEntity<Void> handleInvalidHost() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
    }

    @ExceptionHandler({SourceVersionConflictException.class, OptimisticLockingFailureException.class})
    public ResponseEntity<Void> handleConflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }
}
