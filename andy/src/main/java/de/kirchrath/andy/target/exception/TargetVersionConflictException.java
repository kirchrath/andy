package de.kirchrath.andy.target.exception;

import java.util.UUID;

public class TargetVersionConflictException extends RuntimeException {

    public TargetVersionConflictException(UUID id, Long expected, Long actual) {
        super("Target " + id + " has version " + actual + " instead of " + expected);
    }
}
