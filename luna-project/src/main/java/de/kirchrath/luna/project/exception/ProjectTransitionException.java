package de.kirchrath.luna.project.exception;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class ProjectTransitionException extends RuntimeException {

    public ProjectTransitionException(UUID id, String from, String to) {
        super("Project " + id + " is " + from + " and cannot become " + to);
    }
}
