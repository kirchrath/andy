package de.kirchrath.andy.analysis.exception;

import java.util.UUID;

public class InputNotFoundException extends RuntimeException {

    public InputNotFoundException(UUID id) {
        super("Input " + id + " not found");
    }
}
