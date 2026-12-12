package de.kirchrath.andy.source.outbound;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.Map;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.source.config.SourceProperties;
import de.kirchrath.andy.source.exception.SourceFetchException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Reads JSON from the API of a provider with an access token; no redirects, rate limits are told to the caller. */
@Component
public class JsonApi {

    private static final int TOO_MANY_REQUESTS = 429;
    private static final int UNAUTHORIZED = 401;
    private static final int FORBIDDEN = 403;
    private static final int ERROR = 400;
    private static final int MAX_DETAIL = 300;
    private static final int MAX_BODY_BYTES = 10 * 1024 * 1024;

    private final SourceProperties properties;
    private final HttpClient httpClient;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public JsonApi(SourceProperties properties) {
        this.properties = properties;
        this.httpClient = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(properties.timeout()).build();
    }

    public JsonNode get(URI uri, String accessToken, Map<String, String> headers) {
        var request = HttpRequest.newBuilder(uri).GET().timeout(properties.timeout())
                .header("Authorization", "Bearer " + accessToken).header("Accept", "application/json");
        headers.forEach(request::header);
        try {
            var response = httpClient.send(request.build(), BodyHandlers.ofInputStream());
            try (var stream = response.body()) {
                var bytes = stream.readNBytes(MAX_BODY_BYTES + 1);
                if (response.statusCode() == TOO_MANY_REQUESTS) {
                    throw new SourceFetchException("The server of " + uri.getHost() + " limits the rate",
                            retryAfter(response.headers().firstValue("Retry-After").orElse(null)));
                }
                if (response.statusCode() >= ERROR) {
                    var authentication = response.statusCode() == UNAUTHORIZED || response.statusCode() == FORBIDDEN;
                    throw new SourceFetchException("The server of " + uri.getHost() + " answered with status "
                            + response.statusCode() + errorDetail(bytes), authentication);
                }
                if (bytes.length > MAX_BODY_BYTES) {
                    throw new SourceFetchException("The answer of " + uri.getHost() + " is too large", false);
                }
                return jsonMapper.readTree(bytes);
            }
        } catch (IOException | tools.jackson.core.JacksonException e) {
            throw new SourceFetchException("Reading from " + uri.getHost() + " failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SourceFetchException("Reading from " + uri.getHost() + " was interrupted", e);
        }
    }

    /** The reason the provider gives ({@code error.message} or {@code error}), e.g. an API that is not enabled; may be empty. */
    private String errorDetail(byte[] body) {
        try {
            var error = jsonMapper.readTree(body).path("error");
            var message = error.isObject() ? error.path("message").asString("") : error.asString("");
            return message.isBlank() ? "" : ": " + message.strip().substring(0, Math.min(message.strip().length(), MAX_DETAIL));
        } catch (tools.jackson.core.JacksonException e) {
            return "";
        }
    }

    /** Retry-After in seconds; a date or nothing is "unknown". */
    static Duration retryAfter(String value) {
        try {
            return value == null ? Duration.ZERO : Duration.ofSeconds(Math.max(0, Long.parseLong(value.strip())));
        } catch (NumberFormatException e) {
            return Duration.ZERO;
        }
    }
}
