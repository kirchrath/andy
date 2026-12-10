package de.kirchrath.andy.target.outbound;

import java.net.URI;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.OAuthException;
import de.kirchrath.andy.platform.api.OAuthGateway;
import de.kirchrath.andy.platform.api.OAuthNotConfiguredException;
import de.kirchrath.andy.platform.api.OAuthProvider;
import de.kirchrath.andy.target.data.entity.TargetType;
import de.kirchrath.andy.target.exception.InvalidTargetException;
import de.kirchrath.andy.target.exception.TargetFailureException;

/** The sign-in of the targets at Google: the scope of each target type (write access), the failures as those of a target. */
@Component
public class TargetOAuthClient {

    private static final String CALENDAR_SCOPE = "https://www.googleapis.com/auth/calendar.events";
    private static final String TASKS_SCOPE = "https://www.googleapis.com/auth/tasks";

    private final OAuthGateway gateway;

    public TargetOAuthClient(OAuthGateway gateway) {
        this.gateway = gateway;
    }

    /** The address at which the member gives the consent. */
    public URI authorizationUrl(TargetType type, String state, String codeVerifier) {
        try {
            return gateway.authorizationUrl(OAuthProvider.GOOGLE, scope(type), state, null, codeVerifier);
        } catch (OAuthNotConfiguredException e) {
            throw new InvalidTargetException(e.getMessage());
        }
    }

    /** Swaps the code of the consent for the refresh token. */
    public String refreshToken(String code, String codeVerifier) {
        try {
            return gateway.refreshToken(OAuthProvider.GOOGLE, code, codeVerifier);
        } catch (OAuthNotConfiguredException e) {
            throw new InvalidTargetException(e.getMessage());
        } catch (OAuthException e) {
            throw new TargetFailureException(e.getMessage(), e.isAuthentication());
        }
    }

    /** A new access token; a refresh token Google no longer accepts is an authentication failure. */
    public String accessToken(String refreshToken) {
        try {
            return gateway.accessToken(OAuthProvider.GOOGLE, refreshToken);
        } catch (OAuthNotConfiguredException e) {
            throw new InvalidTargetException(e.getMessage());
        } catch (OAuthException e) {
            throw new TargetFailureException(e.getMessage(), e.isAuthentication());
        }
    }

    private static String scope(TargetType type) {
        return type == TargetType.GOOGLE_CALENDAR ? CALENDAR_SCOPE : TASKS_SCOPE;
    }
}
