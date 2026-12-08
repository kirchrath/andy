package de.kirchrath.andy.source.exception;

import java.time.Duration;

/** Connecting to or reading from the mail server failed. */
public class SourceFetchException extends RuntimeException {

    private final boolean authentication;
    private final Duration retryAfter;

    public SourceFetchException(String message, Throwable cause) {
        super(message, cause);
        this.authentication = cause instanceof jakarta.mail.AuthenticationFailedException;
        this.retryAfter = null;
    }

    public SourceFetchException(String message, boolean authentication) {
        super(message);
        this.authentication = authentication;
        this.retryAfter = null;
    }

    /** The server limits the rate: it asks to wait {@code retryAfter} ({@link Duration#ZERO} if it does not say how long). */
    public SourceFetchException(String message, Duration retryAfter) {
        super(message);
        this.authentication = false;
        this.retryAfter = retryAfter;
    }

    /** How long the server asks to wait, or null if the failure is not a rate limit. */
    public Duration retryAfter() {
        return retryAfter;
    }

    /** The server refused the sign-in: waiting does not help, the member has to connect the source again. */
    public boolean isAuthentication() {
        return authentication;
    }
}
