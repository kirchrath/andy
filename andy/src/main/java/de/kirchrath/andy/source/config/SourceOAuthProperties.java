package de.kirchrath.andy.source.config;

import java.time.Duration;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The OAuth applications of the operator, one per provider ({@code google}, {@code microsoft}); a provider without
 * {@code client-id} cannot be connected.
 *
 * @param redirectUrl   the public address of the callback ({@code /oauth/callback}) as registered at the providers
 * @param stateSecret   signs the state that travels through the browser
 * @param stateValidity how long a member has to give the consent
 * @param providers     the applications by name; the addresses default to those of the provider
 */
@ConfigurationProperties("app.source.oauth")
public record SourceOAuthProperties(String redirectUrl, String stateSecret, Duration stateValidity,
        Map<String, Provider> providers) {

    /**
     * @param apiUrl the base address of the API of the calendar (Google or Microsoft Graph)
     * @param tenant Microsoft only: the directory that signs in ({@code common} if missing)
     */
    public record Provider(String clientId, String clientSecret, String authUrl, String tokenUrl, String apiUrl, String tenant) {
    }
}
