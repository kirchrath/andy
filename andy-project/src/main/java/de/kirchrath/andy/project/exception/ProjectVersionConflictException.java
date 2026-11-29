package de.kirchrath.andy.project.exception;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class ProjectVersionConflictException extends RuntimeException {

    public ProjectVersionConflictException(UUID id, long expected, long actual) {
        super("Project " + id + " has version " + actual + ", but version " + expected + " was edited");
    }
}
