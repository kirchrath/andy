package de.kirchrath.andy.target.inbound;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import de.kirchrath.andy.platform.api.HostNotAllowedException;
import de.kirchrath.andy.target.exception.InvalidTargetException;
import de.kirchrath.andy.target.exception.TargetKindTakenException;
import de.kirchrath.andy.target.exception.TargetNotFoundException;
import de.kirchrath.andy.target.exception.TargetVersionConflictException;

/** The statuses are not declared per annotation, otherwise springdoc would add them to every operation. */
@RestControllerAdvice(assignableTypes = TargetController.class)
public class TargetExceptionHandler {

    @ExceptionHandler(TargetNotFoundException.class)
    public ResponseEntity<Void> handleNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @ExceptionHandler({HostNotAllowedException.class, InvalidTargetException.class})
    public ResponseEntity<Void> handleInvalid() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
    }

    @ExceptionHandler({TargetVersionConflictException.class, TargetKindTakenException.class,
        OptimisticLockingFailureException.class})
    public ResponseEntity<Void> handleConflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }
}
