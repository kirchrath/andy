package de.kirchrath.andy.platform.api;

/** The server may not connect to this host. */
public class HostNotAllowedException extends RuntimeException {

    public HostNotAllowedException(String message) {
        super(message);
    }
}
