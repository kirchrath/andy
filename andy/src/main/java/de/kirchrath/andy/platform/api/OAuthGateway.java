package de.kirchrath.andy.platform.api;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

/** Talks to the OAuth server (with PKCE, and without a client secret if the application has none, as a desktop application) of Google or Microsoft: the consent address, the first token and new access tokens. */
@Component
public class OAuthGateway {

    private static final String GOOGLE_AUTH = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String GOOGLE_TOKEN = "https://oauth2.googleapis.com/token";
    private static final String MICROSOFT_AUTH = "https://login.microsoftonline.com/%s/oauth2/v2.0/authorize";
    private static final String MICROSOFT_TOKEN = "https://login.microsoftonline.com/%s/oauth2/v2.0/token";
    private static final String DEFAULT_MICROSOFT_TENANT = "common";
    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final int BAD_REQUEST = 400;
    private static final int UNAUTHORIZED = 401;
    private static final int SERVER_ERROR = 500;

    private final OAuthProperties oauth;
    private final OAuthApplications applications;
    private final HttpClient httpClient;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public OAuthGateway(OAuthProperties oauth, OAuthApplications applications) {
        this.oauth = oauth;
        this.applications = applications;
        this.httpClient = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(TIMEOUT).build();
    }

    /** The address at which the member gives the consent for the {@code scope}. */
    public URI authorizationUrl(OAuthProvider provider, String scope, String state, String loginHint, String codeVerifier) {
        var application = application(provider);
        var endpoints = endpoints(provider);
        var query = new LinkedHashMap<String, String>();
        query.put("client_id", application.clientId());
        query.put("redirect_uri", oauth.redirectUrl());
        query.put("response_type", "code");
        query.put("scope", scope);
        query.put("state", state);
        query.put("code_challenge", challenge(codeVerifier));
        query.put("code_challenge_method", "S256");
        if (loginHint != null) {
            query.put("login_hint", loginHint);
        }
        if (provider == OAuthProvider.GOOGLE) {
            query.put("access_type", "offline");
            query.put("prompt", "consent");
        }
        return URI.create(authUrl(provider, endpoints) + "?" + form(query));
    }

    /** Swaps the code of the consent for the refresh token. */
    public String refreshToken(OAuthProvider provider, String code, String codeVerifier) {
        application(provider);
        var answer = post(provider, Map.of("grant_type", "authorization_code", "code", code,
                "redirect_uri", oauth.redirectUrl(), "code_verifier", codeVerifier));
        var token = answer.path("refresh_token").asString(null);
        if (token == null) {
            throw new OAuthException("The provider did not send a refresh token", true);
        }
        return token;
    }

    /** A new access token; a refresh token the provider no longer accepts is an authentication failure. */
    public String accessToken(OAuthProvider provider, String refreshToken) {
        var answer = post(provider, Map.of("grant_type", "refresh_token", "refresh_token", refreshToken));
        var token = answer.path("access_token").asString(null);
        if (token == null) {
            throw new OAuthException("The provider did not send an access token", false);
        }
        return token;
    }

    private tools.jackson.databind.JsonNode post(OAuthProvider provider, Map<String, String> fields) {
        var application = application(provider);
        var endpoints = endpoints(provider);
        var body = new LinkedHashMap<>(fields);
        body.put("client_id", application.clientId());
        if (application.clientSecret() != null && !application.clientSecret().isBlank()) {
            body.put("client_secret", application.clientSecret());
        }
        var request = HttpRequest.newBuilder(URI.create(tokenUrl(provider, endpoints)))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .timeout(TIMEOUT)
                .POST(BodyPublishers.ofString(form(body)))
                .build();
        try {
            var response = httpClient.send(request, BodyHandlers.ofString());
            if (response.statusCode() >= SERVER_ERROR) {
                throw new OAuthException("The sign-in server answered with status " + response.statusCode(), false);
            }
            if (response.statusCode() == BAD_REQUEST || response.statusCode() == UNAUTHORIZED) {
                throw new OAuthException("The sign-in server refused the sign-in", true);
            }
            return jsonMapper.readTree(response.body());
        } catch (IOException e) {
            throw new OAuthException("Connecting to the sign-in server failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new OAuthException("Connecting to the sign-in server was interrupted", e);
        }
    }

    private OAuthApplications.OAuthApplication application(OAuthProvider provider) {
        var application = applications.find(provider).orElse(null);
        if (application == null || application.clientId() == null || application.clientId().isBlank()
                || oauth.redirectUrl() == null || oauth.stateSecret() == null) {
            throw new OAuthNotConfiguredException(provider);
        }
        return application;
    }

    private OAuthProperties.Provider endpoints(OAuthProvider provider) {
        var configured = oauth.providers() == null ? null : oauth.providers().get(provider.name().toLowerCase());
        return configured == null ? new OAuthProperties.Provider(null, null, null, null) : configured;
    }

    private static String authUrl(OAuthProvider provider, OAuthProperties.Provider application) {
        if (application.authUrl() != null) {
            return application.authUrl();
        }
        return provider == OAuthProvider.GOOGLE ? GOOGLE_AUTH : MICROSOFT_AUTH.formatted(tenant(application));
    }

    public static String tokenUrl(OAuthProvider provider, OAuthProperties.Provider application) {
        if (application.tokenUrl() != null) {
            return application.tokenUrl();
        }
        return provider == OAuthProvider.GOOGLE ? GOOGLE_TOKEN : MICROSOFT_TOKEN.formatted(tenant(application));
    }

    private static String tenant(OAuthProperties.Provider application) {
        return application.tenant() == null || application.tenant().isBlank() ? DEFAULT_MICROSOFT_TENANT : application.tenant();
    }

    private static String challenge(String codeVerifier) {
        return digest("SHA-256", codeVerifier);
    }

    static String digest(String algorithm, String value) {
        try {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(
                    MessageDigest.getInstance(algorithm).digest(value.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("The digest " + algorithm + " is not available", e);
        }
    }

    private static String form(Map<String, String> fields) {
        return fields.entrySet().stream()
                .map(field -> URLEncoder.encode(field.getKey(), StandardCharsets.UTF_8) + "="
                        + URLEncoder.encode(field.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }
}
