package de.kirchrath.andy.source.exception;

import java.util.UUID;

public class SourceVersionConflictException extends RuntimeException {

    public SourceVersionConflictException(UUID id, Long expected, Long actual) {
        super("Source " + id + " has version " + actual + " instead of " + expected);
    }
}
