package de.kirchrath.andy.contract.exception;

import java.util.UUID;

public class ContractVersionConflictException extends RuntimeException {

    public ContractVersionConflictException(UUID id, long expected, long actual) {
        super("Contract " + id + " has version " + actual + ", but version " + expected + " was edited");
    }
}
