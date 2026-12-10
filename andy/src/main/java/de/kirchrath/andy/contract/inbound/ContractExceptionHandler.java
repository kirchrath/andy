package de.kirchrath.andy.contract.inbound;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import de.kirchrath.andy.contract.exception.ContractNotFoundException;
import de.kirchrath.andy.contract.exception.ContractVersionConflictException;

/** A contract changed by someone else in the meantime is a client conflict, not a server error. */
@RestControllerAdvice(assignableTypes = ContractController.class)
public class ContractExceptionHandler {

    @ExceptionHandler(ContractNotFoundException.class)
    public ResponseEntity<Void> handleNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @ExceptionHandler({ContractVersionConflictException.class, OptimisticLockingFailureException.class})
    public ResponseEntity<Void> handleConflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }
}
