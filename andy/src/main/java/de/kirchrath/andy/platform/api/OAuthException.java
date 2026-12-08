package de.kirchrath.andy.platform.api;

/** The sign-in server refused or could not be reached; {@code authentication}: it refused, so waiting does not help. */
public class OAuthException extends RuntimeException {

    private final boolean authentication;

    public OAuthException(String message, boolean authentication) {
        super(message);
        this.authentication = authentication;
    }

    public OAuthException(String message, Throwable cause) {
        super(message, cause);
        this.authentication = false;
    }

    public boolean isAuthentication() {
        return authentication;
    }
}
