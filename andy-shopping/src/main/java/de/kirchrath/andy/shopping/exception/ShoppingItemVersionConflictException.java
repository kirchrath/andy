package de.kirchrath.andy.shopping.exception;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class ShoppingItemVersionConflictException extends RuntimeException {

    public ShoppingItemVersionConflictException(UUID id, long expected, long actual) {
        super("ShoppingItem " + id + " has version " + actual + ", but version " + expected + " was edited");
    }
}
