package de.kirchrath.andy.source.exception;

/** The settings do not fit the type of the source, e.g. a mail source without host or a calendar without https address. */
public class InvalidSourceException extends RuntimeException {

    public InvalidSourceException(String message) {
        super(message);
    }
}
