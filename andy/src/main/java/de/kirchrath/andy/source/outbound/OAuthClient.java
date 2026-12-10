package de.kirchrath.andy.source.outbound;

import java.net.URI;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.OAuthException;
import de.kirchrath.andy.platform.api.OAuthGateway;
import de.kirchrath.andy.platform.api.OAuthNotConfiguredException;
import de.kirchrath.andy.platform.api.OAuthProvider;
import de.kirchrath.andy.source.data.entity.SourceType;
import de.kirchrath.andy.source.exception.InvalidSourceException;
import de.kirchrath.andy.source.exception.SourceFetchException;

/** The sign-in of the sources with Google or Microsoft: the scopes of each source type, the failures as those of a source. */
@Component
public class OAuthClient {

    private static final String GOOGLE_SCOPE = "https://mail.google.com/";
    private static final String GOOGLE_CALENDAR_SCOPE =
            "https://www.googleapis.com/auth/calendar.readonly https://www.googleapis.com/auth/tasks.readonly";
    private static final String MICROSOFT_CALENDAR_SCOPE = "offline_access Calendars.Read Tasks.Read";
    private static final String MICROSOFT_SCOPE = "https://outlook.office.com/IMAP.AccessAsUser.All offline_access";

    private final OAuthGateway gateway;

    public OAuthClient(OAuthGateway gateway) {
        this.gateway = gateway;
    }

    /** The address at which the member gives the consent. */
    public URI authorizationUrl(SourceType type, String state, String loginHint, String codeVerifier) {
        try {
            return gateway.authorizationUrl(provider(type), scope(type), state, loginHint, codeVerifier);
        } catch (OAuthNotConfiguredException e) {
            throw new InvalidSourceException(e.getMessage());
        }
    }

    /** Swaps the code of the consent for the refresh token. */
    public String refreshToken(SourceType type, String code, String codeVerifier) {
        try {
            return gateway.refreshToken(provider(type), code, codeVerifier);
        } catch (OAuthNotConfiguredException e) {
            throw new InvalidSourceException(e.getMessage());
        } catch (OAuthException e) {
            throw new SourceFetchException(e.getMessage(), e.isAuthentication());
        }
    }

    /** A new access token; a refresh token the provider no longer accepts is an authentication failure. */
    public String accessToken(SourceType type, String refreshToken) {
        try {
            return gateway.accessToken(provider(type), refreshToken);
        } catch (OAuthNotConfiguredException e) {
            throw new InvalidSourceException(e.getMessage());
        } catch (OAuthException e) {
            throw new SourceFetchException(e.getMessage(), e.isAuthentication());
        }
    }

    private static OAuthProvider provider(SourceType type) {
        return type.isGoogle() ? OAuthProvider.GOOGLE : OAuthProvider.MICROSOFT;
    }

    private static String scope(SourceType type) {
        return switch (type) {
            case CALENDAR_GOOGLE -> GOOGLE_CALENDAR_SCOPE;
            case CALENDAR_MICROSOFT -> MICROSOFT_CALENDAR_SCOPE;
            case MAIL_GMAIL -> GOOGLE_SCOPE;
            default -> MICROSOFT_SCOPE;
        };
    }
}
