package de.kirchrath.andy.oauthapp.exception;

/** Only an owner of the tenant may do this. */
public class OAuthApplicationForbiddenException extends RuntimeException {

    public OAuthApplicationForbiddenException(String message) {
        super(message);
    }
}
