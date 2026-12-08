package de.kirchrath.andy.platform.api;

/** The operator did not set up the sign-in with this provider. */
public class OAuthNotConfiguredException extends RuntimeException {

    public OAuthNotConfiguredException(OAuthProvider provider) {
        super("The sign-in with " + provider.name().toLowerCase() + " is not set up on this server");
    }
}
