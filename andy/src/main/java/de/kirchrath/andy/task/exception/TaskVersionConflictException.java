package de.kirchrath.andy.task.exception;

import java.util.UUID;

public class TaskVersionConflictException extends RuntimeException {

    public TaskVersionConflictException(UUID id, long expected, long actual) {
        super("Task " + id + " has version " + actual + ", but version " + expected + " was edited");
    }
}
