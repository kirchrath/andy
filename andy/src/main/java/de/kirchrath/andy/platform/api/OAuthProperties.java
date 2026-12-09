package de.kirchrath.andy.platform.api;

import java.time.Duration;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The settings of the sign-in with the providers ({@code google}, {@code microsoft}) that do not belong to a tenant; the
 * application (client id and secret) of a tenant comes from {@link OAuthApplications}.
 *
 * @param redirectUrl   the public address of the callback ({@code /oauth/callback}) as registered at the providers
 * @param stateSecret   signs the state that travels through the browser
 * @param stateValidity how long a member has to give the consent
 * @param providers     the addresses by provider name; they default to those of the provider
 */
@ConfigurationProperties("app.oauth")
public record OAuthProperties(String redirectUrl, String stateSecret, Duration stateValidity,
        Map<String, Provider> providers) {

    /**
     * @param apiUrl the base address of the API of the calendar (Google or Microsoft Graph)
     * @param tenant Microsoft only: the directory that signs in ({@code common} if missing)
     */
    public record Provider(String authUrl, String tokenUrl, String apiUrl, String tenant) {
    }
}
