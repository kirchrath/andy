package de.kirchrath.andy.project.inbound;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import de.kirchrath.andy.project.exception.ProjectNameConflictException;
import de.kirchrath.andy.project.exception.ProjectNotFoundException;
import de.kirchrath.andy.project.exception.ProjectTransitionException;
import de.kirchrath.andy.project.exception.ProjectVersionConflictException;

/**
 * A project changed by someone else in the meantime, a name that is taken or a status that cannot be reached is a client
 * conflict, not a server error. The statuses are not declared per annotation, otherwise springdoc would add them to every
 * operation.
 */
@RestControllerAdvice(assignableTypes = ProjectController.class)
public class ProjectExceptionHandler {

    @ExceptionHandler(ProjectNotFoundException.class)
    public ResponseEntity<Void> handleNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @ExceptionHandler({ProjectVersionConflictException.class, ProjectNameConflictException.class,
        ProjectTransitionException.class, OptimisticLockingFailureException.class})
    public ResponseEntity<Void> handleConflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }
}
