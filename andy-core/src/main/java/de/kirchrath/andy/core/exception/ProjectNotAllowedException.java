package de.kirchrath.andy.core.exception;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** The chosen project belongs to another life area or is not active. */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class ProjectNotAllowedException extends RuntimeException {

    public ProjectNotAllowedException(UUID projectId) {
        super("Project " + projectId + " cannot be used for this input");
    }
}
