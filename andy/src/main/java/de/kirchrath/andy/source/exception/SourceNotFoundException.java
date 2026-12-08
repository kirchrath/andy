package de.kirchrath.andy.source.exception;

import java.util.UUID;

/** The source does not exist or belongs to another member. */
public class SourceNotFoundException extends RuntimeException {

    public SourceNotFoundException(UUID id) {
        super("Source " + id + " not found");
    }
}
