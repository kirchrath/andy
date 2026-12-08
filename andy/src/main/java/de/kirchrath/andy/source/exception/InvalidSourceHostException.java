package de.kirchrath.andy.source.exception;

/** The server may not connect to this host. */
public class InvalidSourceHostException extends RuntimeException {

    public InvalidSourceHostException(String message) {
        super(message);
    }
}
