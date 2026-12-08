package de.kirchrath.andy.source.exception;

/** Connecting to or reading from the mail server failed. */
public class SourceFetchException extends RuntimeException {

    public SourceFetchException(String message, Throwable cause) {
        super(message, cause);
    }
}
