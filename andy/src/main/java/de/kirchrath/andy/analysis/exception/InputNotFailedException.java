package de.kirchrath.andy.analysis.exception;

import java.util.UUID;

/** Only a failed input can be analyzed again. */
public class InputNotFailedException extends RuntimeException {

    public InputNotFailedException(UUID id) {
        super("Input " + id + " has not failed");
    }
}
