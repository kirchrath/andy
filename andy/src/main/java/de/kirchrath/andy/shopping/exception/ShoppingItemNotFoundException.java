package de.kirchrath.andy.shopping.exception;

import java.util.UUID;

public class ShoppingItemNotFoundException extends RuntimeException {

    public ShoppingItemNotFoundException(UUID id) {
        super("Shopping item " + id + " not found");
    }
}
