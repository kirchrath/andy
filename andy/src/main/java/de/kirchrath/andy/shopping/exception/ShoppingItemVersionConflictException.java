package de.kirchrath.andy.shopping.exception;

import java.util.UUID;

public class ShoppingItemVersionConflictException extends RuntimeException {

    public ShoppingItemVersionConflictException(UUID id, long expected, long actual) {
        super("Shopping item " + id + " has version " + actual + ", but version " + expected + " was edited");
    }
}
