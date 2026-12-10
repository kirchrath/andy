package de.kirchrath.andy.platform.api;

/**
 * Completes the connection of what a member connected at a provider (a source, a target): the consent was given, the
 * {@code code} is to be swapped for the token. Called in the tenant of the verified state; one handler per purpose.
 */
public interface OAuthConnectionHandler {

    /** The purpose in the state that this handler completes. */
    String purpose();

    void complete(OAuthState.Content content, String code);
}
