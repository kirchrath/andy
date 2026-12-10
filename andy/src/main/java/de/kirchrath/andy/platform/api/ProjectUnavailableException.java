package de.kirchrath.andy.platform.api;

import java.util.UUID;

/** The project given for an element does not exist or is not active; a client error. */
public class ProjectUnavailableException extends RuntimeException {

    public ProjectUnavailableException(UUID id) {
        super("Project " + id + " does not exist or is not active");
    }
}
