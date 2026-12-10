package de.kirchrath.andy.shopping.inbound;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import de.kirchrath.andy.shopping.exception.ShoppingItemNotFoundException;
import de.kirchrath.andy.shopping.exception.ShoppingItemVersionConflictException;

/** An item changed by someone else in the meantime is a client conflict, not a server error. */
@RestControllerAdvice(assignableTypes = ShoppingController.class)
public class ShoppingExceptionHandler {

    @ExceptionHandler(ShoppingItemNotFoundException.class)
    public ResponseEntity<Void> handleNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @ExceptionHandler({ShoppingItemVersionConflictException.class, OptimisticLockingFailureException.class})
    public ResponseEntity<Void> handleConflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }
}
