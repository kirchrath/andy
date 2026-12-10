package de.kirchrath.andy.appointment.inbound;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import de.kirchrath.andy.appointment.exception.AppointmentEndBeforeStartException;
import de.kirchrath.andy.appointment.exception.AppointmentNotFoundException;
import de.kirchrath.andy.appointment.exception.AppointmentVersionConflictException;
import de.kirchrath.andy.platform.api.ProjectUnavailableException;

/**
 * An appointment changed by someone else in the meantime is a client conflict, not a server error. The statuses are not
 * declared per annotation, otherwise springdoc would add them to every operation.
 */
@RestControllerAdvice(assignableTypes = AppointmentController.class)
public class AppointmentExceptionHandler {

    @ExceptionHandler(AppointmentNotFoundException.class)
    public ResponseEntity<Void> handleNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @ExceptionHandler(ProjectUnavailableException.class)
    public ResponseEntity<Void> handleUnavailableProject() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
    }

    @ExceptionHandler({AppointmentVersionConflictException.class, OptimisticLockingFailureException.class})
    public ResponseEntity<Void> handleConflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }

    @ExceptionHandler(AppointmentEndBeforeStartException.class)
    public ResponseEntity<Void> handleEndBeforeStart() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
    }
}
