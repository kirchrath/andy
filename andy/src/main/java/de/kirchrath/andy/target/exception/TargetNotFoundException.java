package de.kirchrath.andy.target.exception;

import java.util.UUID;

/** The target does not exist or belongs to another member. */
public class TargetNotFoundException extends RuntimeException {

    public TargetNotFoundException(UUID id) {
        super("Target " + id + " not found");
    }
}
