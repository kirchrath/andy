package de.kirchrath.andy.project.exception;

import java.util.UUID;

public class ProjectTransitionException extends RuntimeException {

    public ProjectTransitionException(UUID id, String from, String to) {
        super("Project " + id + " is " + from + " and cannot become " + to);
    }
}
