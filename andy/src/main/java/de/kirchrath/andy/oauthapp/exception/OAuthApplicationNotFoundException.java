package de.kirchrath.andy.oauthapp.exception;

/** The tenant has no application at this provider. */
public class OAuthApplicationNotFoundException extends RuntimeException {

    public OAuthApplicationNotFoundException(String message) {
        super(message);
    }
}
