package de.kirchrath.andy.target.outbound;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.OAuthProperties;
import de.kirchrath.andy.target.config.TargetProperties;
import de.kirchrath.andy.target.data.entity.TargetType;
import de.kirchrath.andy.target.dto.TargetElement;
import de.kirchrath.andy.target.exception.TargetFailureException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes to the main calendar and the default task list of a Google account (REST, JSON). The id of an event is made from the
 * id of the element (hex), so a repeated transfer overwrites instead of duplicating; Google gives the ids of the tasks.
 * Redirects are not followed.
 */
@Component
public class GoogleTargetClient {

    private static final String API = "https://www.googleapis.com";
    private static final String EVENTS = "/calendar/v3/calendars/primary/events";
    /** The list every Google account has; the shopping list is a list of its own. */
    public static final String DEFAULT_LIST = "@default";
    private static final String LISTS = "/tasks/v1/users/@me/lists";
    private static final String SHOPPING_LIST = "Einkauf";
    private static final String START = "start";
    private static final String DUE_FORMAT = "yyyy-MM-dd'T'00:00:00.000'Z'";
    private static final DateTimeFormatter DUE = DateTimeFormatter.ofPattern(DUE_FORMAT);

    private final TargetProperties properties;
    private final OAuthProperties oauth;
    private final HttpClient httpClient;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public GoogleTargetClient(TargetProperties properties, OAuthProperties oauth) {
        this.properties = properties;
        this.oauth = oauth;
        this.httpClient = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(properties.timeout()).build();
    }

    /** Opens the calendar or the task list, to show the member whether the target works; writes nothing. */
    public void check(TargetType type, String token) {
        var response = call("GET", type == TargetType.GOOGLE_CALENDAR ? "/calendar/v3/calendars/primary"
                : "/tasks/v1/lists/@default", token, null);
        if (response.status() != 200) {
            throw failure(response.status());
        }
    }

    /** The id of the event, or empty if it is gone in the calendar (an update of an event that was deleted there). */
    public Optional<String> saveEvent(String token, TargetElement element, boolean exists) {
        var id = element.id().toString().replace("-", "");
        var body = eventBody(element, id);
        var response = exists ? call("PUT", EVENTS + "/" + id, token, body) : call("POST", EVENTS, token, body);
        if (!exists && response.status() == 409) {
            response = call("PUT", EVENTS + "/" + id, token, body);
        }
        return result(response, id);
    }

    /** The id of the task ({@code externalId} if it is one already), or empty if it is gone in the list. */
    public Optional<String> saveTask(String token, String list, TargetElement element, String externalId) {
        var body = taskBody(element);
        var tasks = "/tasks/v1/lists/" + list + "/tasks";
        var response = externalId == null ? call("POST", tasks, token, body)
                : call("PATCH", tasks + "/" + externalId, token, body);
        if (externalId == null && response.status() / 100 == 2 && response.body().path("id").asString(null) == null) {
            throw new TargetFailureException("Google did not send the id of the task", false);
        }
        return result(response, externalId == null ? response.body().path("id").asString(null) : externalId);
    }

    /** Deletes the task; one that is gone already is as good as deleted. */
    public void deleteTask(String token, String list, String externalId) {
        var response = call("DELETE", "/tasks/v1/lists/" + list + "/tasks/" + externalId, token, null);
        if (response.status() / 100 != 2 && response.status() != 404 && response.status() != 410) {
            throw failure(response.status());
        }
    }

    /** The id of the list "Einkauf" of the account; it is made if the account has none. */
    public String shoppingList(String token) {
        String page = null;
        do {
            var response = call("GET", LISTS + (page == null ? "" : "?pageToken=" + page), token, null);
            if (response.status() != 200) {
                throw failure(response.status());
            }
            for (var list : response.body().path("items")) {
                if (SHOPPING_LIST.equals(list.path("title").asString(null)) && list.path("id").asString(null) != null) {
                    return list.path("id").asString();
                }
            }
            page = response.body().path("nextPageToken").asString(null);
        } while (page != null);
        var created = call("POST", LISTS, token, Map.of("title", SHOPPING_LIST));
        if (created.status() / 100 != 2) {
            throw failure(created.status());
        }
        var id = created.body().path("id").asString(null);
        if (id == null) {
            throw new TargetFailureException("Google did not send the id of the list", false);
        }
        return id;
    }

    private Optional<String> result(Response response, String id) {
        if (response.status() == 404 || response.status() == 410) {
            return Optional.empty();
        }
        if (response.status() / 100 != 2) {
            throw failure(response.status());
        }
        return Optional.of(id);
    }

    private Map<String, Object> eventBody(TargetElement element, String id) {
        var body = new LinkedHashMap<String, Object>();
        body.put("id", id);
        body.put("summary", element.title());
        body.put("description", text(element));
        if (element.location() != null) {
            body.put("location", element.location());
        }
        body.put("status", element.cancelled() ? "cancelled" : "confirmed");
        if (element.link() != null) {
            body.put("source", source(element.link()));
        }
        if (element.allDay()) {
            var zone = ZoneId.systemDefault();
            var first = element.start().atZoneSameInstant(zone).toLocalDate();
            var last = element.end() == null ? first : element.end().atZoneSameInstant(zone).toLocalDate();
            body.put(START, Map.of("date", first.toString()));
            body.put("end", Map.of("date", last.plusDays(1).toString()));
        } else {
            body.put(START, Map.of("dateTime", rfc3339(element.start())));
            body.put("end", Map.of("dateTime", rfc3339(element.end() == null ? element.start() : element.end())));
        }
        return body;
    }

    /** Google keeps the day of the due date as midnight UTC; it has no priority, the link ends the notes. */
    private Map<String, Object> taskBody(TargetElement element) {
        var body = new LinkedHashMap<String, Object>();
        body.put("title", element.title());
        body.put("notes", text(element));
        body.put("status", element.done() ? "completed" : "needsAction");
        body.put("completed", element.done() && element.doneDate() != null ? utc(element.doneDate()) : null);
        body.put("due", element.due() == null ? null
                : DUE.format(element.due().atZoneSameInstant(ZoneId.systemDefault()).toLocalDate().atStartOfDay(ZoneOffset.UTC)));
        return body;
    }

    private static String utc(OffsetDateTime time) {
        return rfc3339(time.withOffsetSameInstant(ZoneOffset.UTC));
    }

    /** With seconds, which {@code toString} leaves out when they are zero. */
    private static String rfc3339(OffsetDateTime time) {
        return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(time);
    }

    private static Map<String, String> source(String link) {
        var source = new LinkedHashMap<String, String>();
        source.put("title", "Andy");
        source.put("url", link);
        return source;
    }

    private static String text(TargetElement element) {
        return Stream.of(element.description(), element.link()).filter(Objects::nonNull)
                .collect(Collectors.joining("\n\n"));
    }

    private Response call(String method, String path, String token, Map<String, Object> body) {
        var builder = HttpRequest.newBuilder(URI.create(base(oauth) + path)).timeout(properties.timeout())
                .header("Authorization", "Bearer " + token);
        if (body == null) {
            builder.method(method, BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", "application/json; charset=utf-8")
                    .method(method, BodyPublishers.ofString(jsonMapper.writeValueAsString(body)));
        }
        try {
            var response = httpClient.send(builder.build(), BodyHandlers.ofString());
            return new Response(response.statusCode(), response.body().isBlank()
                    ? jsonMapper.createObjectNode() : readTree(response.body()));
        } catch (IOException e) {
            throw new TargetFailureException("Connecting to Google failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TargetFailureException("Connecting to Google was interrupted", e);
        }
    }

    static String base(OAuthProperties oauth) {
        var configured = oauth.providers() == null ? null : oauth.providers().get("google");
        return configured == null || configured.apiUrl() == null ? API : configured.apiUrl();
    }

    private tools.jackson.databind.JsonNode readTree(String text) {
        try {
            return jsonMapper.readTree(text);
        } catch (tools.jackson.core.JacksonException e) {
            return jsonMapper.createObjectNode();
        }
    }

    private static TargetFailureException failure(int status) {
        return new TargetFailureException("Google answered with status " + status, status == 401);
    }

    private record Response(int status, tools.jackson.databind.JsonNode body) {
    }
}
