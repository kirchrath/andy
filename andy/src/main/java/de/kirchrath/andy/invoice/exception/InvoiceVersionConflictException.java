package de.kirchrath.andy.invoice.exception;

import java.util.UUID;

public class InvoiceVersionConflictException extends RuntimeException {

    public InvoiceVersionConflictException(UUID id, long expected, long actual) {
        super("Invoice " + id + " has version " + actual + ", but version " + expected + " was edited");
    }
}
