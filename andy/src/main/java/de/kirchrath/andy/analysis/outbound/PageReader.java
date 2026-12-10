package de.kirchrath.andy.analysis.outbound;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

import org.jsoup.Jsoup;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.config.AnalysisPageProperties;
import de.kirchrath.andy.analysis.exception.PageUnavailableException;
import de.kirchrath.andy.platform.api.HostNotAllowedException;
import de.kirchrath.andy.platform.api.HostPolicy;

/** Reads the text of a web page. Every address, also after a redirect, is checked by the host policy, so a link cannot reach the network of the server. */
@Component
public class PageReader {

    private static final int OK = 200;
    private static final int REDIRECTION = 300;
    private static final int BAD_REQUEST = 400;
    private static final String LINE_BREAKING_ELEMENTS = "p, div, li, tr, h1, h2, h3, h4, h5, h6, br";

    private final HostPolicy hostPolicy;
    private final AnalysisPageProperties properties;
    private final HttpClient httpClient;

    public PageReader(HostPolicy hostPolicy, AnalysisPageProperties properties) {
        this.hostPolicy = hostPolicy;
        this.properties = properties;
        this.httpClient = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).connectTimeout(properties.timeout()).build();
    }

    /** The address, if the text is nothing but one http(s) link. */
    public static Optional<URI> linkOf(String text) {
        var stripped = text == null ? "" : text.strip();
        var lower = stripped.toLowerCase(Locale.ROOT);
        if (stripped.isEmpty() || stripped.chars().anyMatch(Character::isWhitespace)
                || !(lower.startsWith("http://") || lower.startsWith("https://"))) {
            return Optional.empty();
        }
        try {
            var uri = new URI(stripped);
            return uri.getHost() == null ? Optional.empty() : Optional.of(uri);
        } catch (URISyntaxException e) {
            return Optional.empty();
        }
    }

    /** The title and the text of the page, at most {@code max-bytes} of it. */
    public String read(URI address) {
        var uri = address;
        for (var hop = 0; hop <= properties.maxRedirects(); hop++) {
            check(uri);
            var response = send(uri);
            var status = response.status();
            if (status >= REDIRECTION && status < BAD_REQUEST) {
                uri = redirectTarget(uri, response);
                continue;
            }
            if (status != OK) {
                throw new PageUnavailableException("The page answered with status " + status);
            }
            return text(response);
        }
        throw new PageUnavailableException("The page redirects too often");
    }

    private void check(URI uri) {
        if (uri.getUserInfo() != null || uri.getHost() == null || !hostPolicy.allowsScheme(uri.getScheme())) {
            throw new PageUnavailableException("The address of the page is not allowed");
        }
        try {
            hostPolicy.check(uri.getHost());
        } catch (HostNotAllowedException e) {
            throw new PageUnavailableException(e.getMessage());
        }
    }

    private Answer send(URI uri) {
        var request = HttpRequest.newBuilder(uri).GET().timeout(properties.timeout())
                .header("Accept", "text/html, text/plain;q=0.9").build();
        try {
            var response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            return new Answer(response.statusCode(), response.headers(), bodyOf(response));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PageUnavailableException("The page was not read");
        } catch (IOException e) {
            throw new PageUnavailableException("The page is not reachable");
        }
    }

    /** The beginning of the body; whatever is longer than {@code max-bytes} is not read, and the connection is closed either way. */
    private byte[] bodyOf(HttpResponse<java.io.InputStream> response) {
        try (var stream = response.body()) {
            return stream.readNBytes(properties.maxBytes());
        } catch (IOException e) {
            throw new PageUnavailableException("The page could not be read");
        }
    }

    private record Answer(int status, java.net.http.HttpHeaders headers, byte[] body) {
    }

    private static URI redirectTarget(URI from, Answer response) {
        var location = response.headers().firstValue("Location")
                .orElseThrow(() -> new PageUnavailableException("The page redirects without a target"));
        try {
            return from.resolve(location);
        } catch (IllegalArgumentException e) {
            throw new PageUnavailableException("The page redirects to an invalid address");
        }
    }

    private static String text(Answer response) {
        var type = response.headers().firstValue("Content-Type").orElse("text/html").toLowerCase(Locale.ROOT);
        var html = type.startsWith("text/html") || type.startsWith("application/xhtml");
        if (!html && !type.startsWith("text/plain")) {
            throw new PageUnavailableException("The page is neither HTML nor text");
        }
        var body = new String(response.body(), StandardCharsets.UTF_8);
        var text = html ? htmlText(body) : body.strip();
        if (text.isBlank()) {
            throw new PageUnavailableException("The page has no text");
        }
        return text;
    }

    private static String htmlText(String html) {
        var document = Jsoup.parse(html);
        document.select(LINE_BREAKING_ELEMENTS).after("\n");
        var title = document.title().strip();
        var body = document.body().wholeText()
                .replace(' ', ' ')
                .replaceAll("[ \\t\\x0B\\f\\r]+\\n", "\n")
                .replaceAll("\\n{3,}", "\n\n")
                .strip();
        return title.isEmpty() ? body : title + "\n\n" + body;
    }
}
