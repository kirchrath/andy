package de.kirchrath.andy.note.inbound;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import de.kirchrath.andy.note.exception.NoteNotFoundException;
import de.kirchrath.andy.note.exception.NoteVersionConflictException;
import de.kirchrath.andy.platform.api.ProjectUnavailableException;

/**
 * A note changed by someone else in the meantime is a client conflict, not a server error. The statuses are not
 * declared per annotation, otherwise springdoc would add them to every operation.
 */
@RestControllerAdvice(assignableTypes = NoteController.class)
public class NoteExceptionHandler {

    @ExceptionHandler(NoteNotFoundException.class)
    public ResponseEntity<Void> handleNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @ExceptionHandler(ProjectUnavailableException.class)
    public ResponseEntity<Void> handleUnavailableProject() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
    }

    @ExceptionHandler({NoteVersionConflictException.class, OptimisticLockingFailureException.class})
    public ResponseEntity<Void> handleConflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }
}
