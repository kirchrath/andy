package de.kirchrath.andy.source.outbound;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.source.config.SourceOAuthProperties;
import de.kirchrath.andy.source.config.SourceProperties;
import de.kirchrath.andy.source.data.entity.SourceType;
import de.kirchrath.andy.source.exception.InvalidSourceException;
import de.kirchrath.andy.source.exception.SourceFetchException;
import tools.jackson.databind.json.JsonMapper;

/** Talks to the OAuth server of Google or Microsoft: the consent address, the first token and new access tokens. */
@Component
public class OAuthClient {

    private static final String GOOGLE_AUTH = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String GOOGLE_TOKEN = "https://oauth2.googleapis.com/token";
    private static final String GOOGLE_SCOPE = "https://mail.google.com/";
    private static final String GOOGLE_CALENDAR_SCOPE =
            "https://www.googleapis.com/auth/calendar.readonly https://www.googleapis.com/auth/tasks.readonly";
    private static final String MICROSOFT_CALENDAR_SCOPE = "offline_access Calendars.Read Tasks.Read";
    private static final String MICROSOFT_AUTH = "https://login.microsoftonline.com/%s/oauth2/v2.0/authorize";
    private static final String MICROSOFT_TOKEN = "https://login.microsoftonline.com/%s/oauth2/v2.0/token";
    private static final String MICROSOFT_SCOPE = "https://outlook.office.com/IMAP.AccessAsUser.All offline_access";
    private static final String DEFAULT_MICROSOFT_TENANT = "common";
    private static final int BAD_REQUEST = 400;
    private static final int UNAUTHORIZED = 401;
    private static final int SERVER_ERROR = 500;

    private final SourceOAuthProperties oauth;
    private final SourceProperties properties;
    private final HttpClient httpClient;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public OAuthClient(SourceOAuthProperties oauth, SourceProperties properties) {
        this.oauth = oauth;
        this.properties = properties;
        this.httpClient = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(properties.timeout()).build();
    }

    /** The address at which the member gives the consent. */
    public URI authorizationUrl(SourceType type, String state, String loginHint) {
        var provider = provider(type);
        var google = type.isGoogle();
        var query = new LinkedHashMap<String, String>();
        query.put("client_id", provider.clientId());
        query.put("redirect_uri", oauth.redirectUrl());
        query.put("response_type", "code");
        query.put("scope", scope(type));
        query.put("state", state);
        query.put("login_hint", loginHint);
        if (google) {
            query.put("access_type", "offline");
            query.put("prompt", "consent");
        }
        return URI.create(authUrl(type, provider) + "?" + form(query));
    }

    /** Swaps the code of the consent for the refresh token. */
    public String refreshToken(SourceType type, String code) {
        var provider = provider(type);
        var answer = post(type, provider, Map.of("grant_type", "authorization_code", "code", code,
                "redirect_uri", oauth.redirectUrl()));
        var token = answer.path("refresh_token").asString(null);
        if (token == null) {
            throw new SourceFetchException("The provider did not send a refresh token", true);
        }
        return token;
    }

    /** A new access token; a refresh token the provider no longer accepts is an authentication failure. */
    public String accessToken(SourceType type, String refreshToken) {
        var provider = provider(type);
        var answer = post(type, provider, Map.of("grant_type", "refresh_token", "refresh_token", refreshToken));
        var token = answer.path("access_token").asString(null);
        if (token == null) {
            throw new SourceFetchException("The provider did not send an access token", false);
        }
        return token;
    }

    private tools.jackson.databind.JsonNode post(SourceType type, SourceOAuthProperties.Provider provider,
            Map<String, String> fields) {
        var body = new LinkedHashMap<>(fields);
        body.put("client_id", provider.clientId());
        body.put("client_secret", provider.clientSecret());
        var request = HttpRequest.newBuilder(URI.create(tokenUrl(type, provider)))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .timeout(properties.timeout())
                .POST(BodyPublishers.ofString(form(body)))
                .build();
        try {
            var response = httpClient.send(request, BodyHandlers.ofString());
            if (response.statusCode() >= SERVER_ERROR) {
                throw new SourceFetchException("The sign-in server answered with status " + response.statusCode(), false);
            }
            if (response.statusCode() == BAD_REQUEST || response.statusCode() == UNAUTHORIZED) {
                throw new SourceFetchException("The sign-in server refused the sign-in", true);
            }
            return jsonMapper.readTree(response.body());
        } catch (IOException e) {
            throw new SourceFetchException("Connecting to the sign-in server failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SourceFetchException("Connecting to the sign-in server was interrupted", e);
        }
    }

    private SourceOAuthProperties.Provider provider(SourceType type) {
        var name = type.isGoogle() ? "google" : "microsoft";
        var provider = oauth.providers() == null ? null : oauth.providers().get(name);
        if (provider == null || provider.clientId() == null || provider.clientId().isBlank() || oauth.redirectUrl() == null
                || oauth.stateSecret() == null) {
            throw new InvalidSourceException("The sign-in with " + name + " is not set up on this server");
        }
        return provider;
    }

    private static String scope(SourceType type) {
        return switch (type) {
            case CALENDAR_GOOGLE -> GOOGLE_CALENDAR_SCOPE;
            case CALENDAR_MICROSOFT -> MICROSOFT_CALENDAR_SCOPE;
            case MAIL_GMAIL -> GOOGLE_SCOPE;
            default -> MICROSOFT_SCOPE;
        };
    }

    private static String authUrl(SourceType type, SourceOAuthProperties.Provider provider) {
        if (provider.authUrl() != null) {
            return provider.authUrl();
        }
        return type.isGoogle() ? GOOGLE_AUTH : MICROSOFT_AUTH.formatted(tenant(provider));
    }

    static String tokenUrl(SourceType type, SourceOAuthProperties.Provider provider) {
        if (provider.tokenUrl() != null) {
            return provider.tokenUrl();
        }
        return type.isGoogle() ? GOOGLE_TOKEN : MICROSOFT_TOKEN.formatted(tenant(provider));
    }

    private static String tenant(SourceOAuthProperties.Provider provider) {
        return provider.tenant() == null || provider.tenant().isBlank() ? DEFAULT_MICROSOFT_TENANT : provider.tenant();
    }

    private static String form(Map<String, String> fields) {
        return fields.entrySet().stream()
                .map(field -> URLEncoder.encode(field.getKey(), StandardCharsets.UTF_8) + "="
                        + URLEncoder.encode(field.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }
}
