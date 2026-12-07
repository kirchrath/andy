package de.kirchrath.andy.member.inbound;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import de.kirchrath.andy.member.exception.MemberConflictException;
import de.kirchrath.andy.member.exception.MemberForbiddenException;

/** The statuses are not declared per annotation, otherwise springdoc would add them to every operation. */
@RestControllerAdvice(assignableTypes = MemberController.class)
public class MemberExceptionHandler {

    @ExceptionHandler(MemberConflictException.class)
    public ResponseEntity<Void> handleConflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }

    @ExceptionHandler(MemberForbiddenException.class)
    public ResponseEntity<Void> handleForbidden() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }
}
