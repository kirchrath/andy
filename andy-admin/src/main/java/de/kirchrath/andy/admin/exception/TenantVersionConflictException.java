package de.kirchrath.andy.admin.exception;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class TenantVersionConflictException extends RuntimeException {

    public TenantVersionConflictException(UUID id, long expected, long actual) {
        super("Tenant " + id + " has version " + actual + ", but version " + expected + " was edited");
    }
}
