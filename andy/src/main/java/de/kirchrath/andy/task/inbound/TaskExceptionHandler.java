package de.kirchrath.andy.task.inbound;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import de.kirchrath.andy.task.exception.TaskNotFoundException;
import de.kirchrath.andy.task.exception.TaskVersionConflictException;
import de.kirchrath.andy.platform.api.ProjectUnavailableException;

/**
 * A task changed by someone else in the meantime is a client conflict, not a server error. The statuses are not
 * declared per annotation, otherwise springdoc would add them to every operation.
 */
@RestControllerAdvice(assignableTypes = TaskController.class)
public class TaskExceptionHandler {

    @ExceptionHandler(TaskNotFoundException.class)
    public ResponseEntity<Void> handleNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @ExceptionHandler(ProjectUnavailableException.class)
    public ResponseEntity<Void> handleUnavailableProject() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
    }

    @ExceptionHandler({TaskVersionConflictException.class, OptimisticLockingFailureException.class})
    public ResponseEntity<Void> handleConflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }
}
