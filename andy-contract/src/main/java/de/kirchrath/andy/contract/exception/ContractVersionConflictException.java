package de.kirchrath.andy.contract.exception;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class ContractVersionConflictException extends RuntimeException {

    public ContractVersionConflictException(UUID id, long expected, long actual) {
        super("Contract " + id + " has version " + actual + ", but version " + expected + " was edited");
    }
}
