package de.kirchrath.andy.analysis.exception;

/** The base URL of an AI provider may not be used. */
public class InvalidBaseUrlException extends RuntimeException {

    public InvalidBaseUrlException(String message) {
        super(message);
    }
}
