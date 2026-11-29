package de.kirchrath.luna.project.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** The name is already used by another project of the area that is not rejected. */
@ResponseStatus(HttpStatus.CONFLICT)
public class ProjectNameConflictException extends RuntimeException {

    public ProjectNameConflictException(String name) {
        super("A project named '" + name + "' exists already in this area");
    }
}
