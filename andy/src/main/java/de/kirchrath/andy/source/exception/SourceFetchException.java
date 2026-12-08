package de.kirchrath.andy.source.exception;

/** Connecting to or reading from the mail server failed. */
public class SourceFetchException extends RuntimeException {

    private final boolean authentication;

    public SourceFetchException(String message, Throwable cause) {
        super(message, cause);
        this.authentication = cause instanceof jakarta.mail.AuthenticationFailedException;
    }

    public SourceFetchException(String message, boolean authentication) {
        super(message);
        this.authentication = authentication;
    }

    /** The server refused the sign-in: waiting does not help, the member has to connect the source again. */
    public boolean isAuthentication() {
        return authentication;
    }
}
