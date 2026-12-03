package de.kirchrath.andy.invoice.exception;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class InvoiceVersionConflictException extends RuntimeException {

    public InvoiceVersionConflictException(UUID id, long expected, long actual) {
        super("Invoice " + id + " has version " + actual + ", but version " + expected + " was edited");
    }
}
