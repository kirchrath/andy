package de.kirchrath.andy.project.exception;

import java.util.UUID;

public class ProjectVersionConflictException extends RuntimeException {

    public ProjectVersionConflictException(UUID id, long expected, long actual) {
        super("Project " + id + " has version " + actual + ", but version " + expected + " was edited");
    }
}
