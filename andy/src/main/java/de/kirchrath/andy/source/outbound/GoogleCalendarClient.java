package de.kirchrath.andy.source.outbound;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.source.api.SourceTaskPriorityDto;
import tools.jackson.databind.JsonNode;

/** The Google Calendar API (events, series expanded) and the Google Tasks API (default list). */
@Component
public class GoogleCalendarClient {

    private static final int EVENT_PAGE = 250;
    private static final int TASK_PAGE = 100;

    private final JsonApi api;

    public GoogleCalendarClient(JsonApi api) {
        this.api = api;
    }

    List<CalendarEntry> events(String base, String token, ZonedDateTime from, ZonedDateTime until, ZoneId zone) {
        var entries = new ArrayList<CalendarEntry>();
        String page = null;
        do {
            var uri = base + "/calendar/v3/calendars/primary/events?singleEvents=true&maxResults=" + EVENT_PAGE
                    + "&timeMin=" + encode(from.toOffsetDateTime().toString()) + "&timeMax="
                    + encode(until.toOffsetDateTime().toString()) + (page == null ? "" : "&pageToken=" + encode(page));
            var answer = api.get(URI.create(uri), token, Map.of());
            for (var item : answer.path("items")) {
                if (!"cancelled".equals(item.path("status").asString(""))) {
                    entries.add(event(item, zone));
                }
            }
            page = answer.path("nextPageToken").asString(null);
        } while (page != null);
        return entries;
    }

    List<CalendarEntry> tasks(String base, String token, ZonedDateTime from, ZoneId zone) {
        var entries = new ArrayList<CalendarEntry>();
        String page = null;
        do {
            var uri = base + "/tasks/v1/lists/@default/tasks?showCompleted=true&showHidden=true&maxResults=" + TASK_PAGE
                    + (page == null ? "" : "&pageToken=" + encode(page));
            var answer = api.get(URI.create(uri), token, Map.of());
            for (var item : answer.path("items")) {
                var completed = "completed".equals(item.path("status").asString(""));
                var completedAt = item.path("completed").asString(null);
                if (completed && completedAt != null && OffsetDateTime.parse(completedAt).isBefore(from.toOffsetDateTime())) {
                    continue;
                }
                var due = item.path("due").asString(null);
                entries.add(new CalendarEntry.Todo(item.path("id").asString(), text(item, "title", "(untitled)"),
                        text(item, "notes", null), due == null ? null : dueDate(due, zone), SourceTaskPriorityDto.NORMAL,
                        completed));
            }
            page = answer.path("nextPageToken").asString(null);
        } while (page != null);
        return entries;
    }

    private static CalendarEntry event(JsonNode item, ZoneId zone) {
        var start = item.path("start");
        var end = item.path("end");
        var key = item.path("id").asString();
        var title = text(item, "summary", "(untitled)");
        if (start.has("date")) {
            return Entries.allDay(key, title, LocalDate.parse(start.path("date").asString()),
                    LocalDate.parse(end.path("date").asString()), text(item, "location", null), text(item, "description", null),
                    zone);
        }
        return new CalendarEntry.Event(key, title,
                OffsetDateTime.parse(start.path("dateTime").asString()).atZoneSameInstant(zone).toOffsetDateTime(),
                OffsetDateTime.parse(end.path("dateTime").asString()).atZoneSameInstant(zone).toOffsetDateTime(), false,
                text(item, "location", null), text(item, "description", null));
    }

    /** Google gives the due date as midnight UTC of the day; the day counts, in the zone of the server. */
    private static OffsetDateTime dueDate(String due, ZoneId zone) {
        return OffsetDateTime.parse(due).toLocalDate().atStartOfDay(zone).toOffsetDateTime();
    }

    private static String text(JsonNode item, String field, String fallback) {
        var value = item.path(field).asString("").strip();
        return value.isEmpty() ? fallback : value;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
