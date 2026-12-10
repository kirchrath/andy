package de.kirchrath.andy.platform.api;

/** The tenant did not set up the sign-in with this provider. */
public class OAuthNotConfiguredException extends RuntimeException {

    public OAuthNotConfiguredException(OAuthProvider provider) {
        super("The sign-in with " + provider.name().toLowerCase() + " is not set up for this tenant");
    }
}
