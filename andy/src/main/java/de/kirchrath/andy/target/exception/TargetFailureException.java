package de.kirchrath.andy.target.exception;

/** Connecting to or writing to the target failed; {@code authentication}: the target refused the sign-in. */
public class TargetFailureException extends RuntimeException {

    private final boolean authentication;

    public TargetFailureException(String message, boolean authentication) {
        super(message);
        this.authentication = authentication;
    }

    public TargetFailureException(String message, Throwable cause) {
        super(message, cause);
        this.authentication = false;
    }

    public boolean isAuthentication() {
        return authentication;
    }
}
