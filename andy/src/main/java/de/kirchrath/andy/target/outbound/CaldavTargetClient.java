package de.kirchrath.andy.target.outbound;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.target.config.TargetProperties;
import de.kirchrath.andy.target.exception.TargetFailureException;

/** Writes to a calendar over CalDAV with the HTTP client of the JDK; redirects are not followed (no way into the network). */
@Component
public class CaldavTargetClient {

    private final TargetProperties properties;
    private final HttpClient httpClient;

    public CaldavTargetClient(TargetProperties properties) {
        this.properties = properties;
        this.httpClient = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(properties.timeout()).build();
    }

    /** Asks for the calendar, to show the member whether the target works; writes nothing. */
    public void check(CaldavTargetAccount account) {
        var status = send(account, "PROPFIND", "0",
                "<d:propfind xmlns:d=\"DAV:\"><d:prop><d:resourcetype/></d:prop></d:propfind>");
        if (status != 207 && status != 200) {
            throw failure(account, status);
        }
    }

    /**
     * Writes the entry {@code uid}.ics of the calendar. An update ({@code exists}) only replaces an entry that is there; if it
     * is not, nothing is written and the result is {@code false}: the entry was deleted in the calendar.
     */
    public boolean put(CaldavTargetAccount account, java.util.UUID uid, String content, boolean exists) {
        var base = account.url().toString();
        var url = java.net.URI.create((base.endsWith("/") ? base : base + "/") + uid + ".ics");
        var builder = HttpRequest.newBuilder(url).method("PUT", BodyPublishers.ofString(content))
                .header("Authorization", authorization(account))
                .header("Content-Type", "text/calendar; charset=utf-8").timeout(properties.timeout());
        if (exists) {
            builder.header("If-Match", "*");
        }
        var status = execute(account, builder.build());
        if (exists && (status == 404 || status == 412)) {
            return false;
        }
        if (status != 200 && status != 201 && status != 204) {
            throw failure(account, status);
        }
        return true;
    }

    /** Deletes the entry {@code uid}.ics; an entry that is not there any more is as good as deleted. */
    public void delete(CaldavTargetAccount account, java.util.UUID uid) {
        var base = account.url().toString();
        var url = java.net.URI.create((base.endsWith("/") ? base : base + "/") + uid + ".ics");
        var status = execute(account, HttpRequest.newBuilder(url).DELETE()
                .header("Authorization", authorization(account)).timeout(properties.timeout()).build());
        if (status / 100 != 2 && status != 404) {
            throw failure(account, status);
        }
    }

    private int send(CaldavTargetAccount account, String method, String depth, String body) {
        return execute(account, HttpRequest.newBuilder(account.url())
                .method(method, BodyPublishers.ofString(body))
                .header("Authorization", authorization(account))
                .header("Depth", depth)
                .header("Content-Type", "application/xml; charset=utf-8")
                .timeout(properties.timeout())
                .build());
    }

    private static String authorization(CaldavTargetAccount account) {
        return "Basic " + Base64.getEncoder()
                .encodeToString((account.username() + ":" + account.password()).getBytes(StandardCharsets.UTF_8));
    }

    private int execute(CaldavTargetAccount account, HttpRequest request) {
        try {
            return httpClient.send(request, BodyHandlers.discarding()).statusCode();
        } catch (IOException e) {
            throw new TargetFailureException("Connecting to " + account.name() + " failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TargetFailureException("Connecting to " + account.name() + " was interrupted", e);
        }
    }

    private static TargetFailureException failure(CaldavTargetAccount account, int status) {
        return new TargetFailureException("The server of " + account.name() + " answered with status " + status,
                status == 401 || status == 403);
    }
}
