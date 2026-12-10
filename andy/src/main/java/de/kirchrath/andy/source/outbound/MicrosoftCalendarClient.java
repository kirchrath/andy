package de.kirchrath.andy.source.outbound;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.source.api.SourceTaskPriorityDto;
import tools.jackson.databind.JsonNode;

/** Microsoft Graph: the events of the calendar (series expanded) and the tasks of the default list of To Do. */
@Component
public class MicrosoftCalendarClient {

    private static final Map<String, String> UTC_TEXT = Map.of("Prefer",
            "outlook.timezone=\"UTC\", outlook.body-content-type=\"text\"");
    private static final int PAGE = 100;

    private final JsonApi api;

    public MicrosoftCalendarClient(JsonApi api) {
        this.api = api;
    }

    List<CalendarEntry> events(String base, String token, ZonedDateTime from, ZonedDateTime until, ZoneId zone) {
        var entries = new ArrayList<CalendarEntry>();
        var uri = base + "/v1.0/me/calendarView?$top=" + PAGE + "&startDateTime="
                + encode(from.toInstant().toString()) + "&endDateTime=" + encode(until.toInstant().toString());
        while (uri != null) {
            var answer = api.get(URI.create(uri), token, UTC_TEXT);
            for (var item : answer.path("value")) {
                if (!item.path("isCancelled").asBoolean(false)) {
                    entries.add(event(item, zone));
                }
            }
            uri = answer.path("@odata.nextLink").asString(null);
        }
        return entries;
    }

    List<CalendarEntry> tasks(String base, String token, ZonedDateTime from, ZoneId zone) {
        var entries = new ArrayList<CalendarEntry>();
        var lists = api.get(URI.create(base + "/v1.0/me/todo/lists"), token, Map.of()).path("value");
        String listId = null;
        for (var list : lists) {
            if ("defaultList".equals(list.path("wellknownListName").asString(""))) {
                listId = list.path("id").asString();
            }
        }
        if (listId == null) {
            return entries;
        }
        var uri = base + "/v1.0/me/todo/lists/" + encode(listId) + "/tasks?$top=" + PAGE;
        while (uri != null) {
            var answer = api.get(URI.create(uri), token, UTC_TEXT);
            for (var item : answer.path("value")) {
                var completed = "completed".equals(item.path("status").asString(""));
                var completedAt = item.path("completedDateTime").path("dateTime").asString(null);
                if (completed && completedAt != null && utc(completedAt).isBefore(from.toOffsetDateTime())) {
                    continue;
                }
                var due = item.path("dueDateTime").path("dateTime").asString(null);
                entries.add(new CalendarEntry.Todo(item.path("id").asString(), text(item.path("title").asString(""), "(untitled)"),
                        text(item.path("body").path("content").asString(""), null),
                        due == null ? null : utc(due).atZoneSameInstant(zone).toOffsetDateTime(),
                        priority(item.path("importance").asString("normal")), completed));
            }
            uri = answer.path("@odata.nextLink").asString(null);
        }
        return entries;
    }

    private static CalendarEntry event(JsonNode item, ZoneId zone) {
        var start = item.path("start").path("dateTime").asString();
        var end = item.path("end").path("dateTime").asString();
        var key = item.path("id").asString();
        var title = text(item.path("subject").asString(""), "(untitled)");
        var location = text(item.path("location").path("displayName").asString(""), null);
        var description = text(item.path("body").path("content").asString(""), null);
        if (item.path("isAllDay").asBoolean(false)) {
            return Entries.allDay(key, title, LocalDateTime.parse(start).toLocalDate(), LocalDateTime.parse(end).toLocalDate(),
                    location, description, zone);
        }
        return new CalendarEntry.Event(key, title, utc(start).atZoneSameInstant(zone).toOffsetDateTime(),
                utc(end).atZoneSameInstant(zone).toOffsetDateTime(), false, location, description);
    }

    private static OffsetDateTime utc(String dateTime) {
        return LocalDateTime.parse(dateTime).atOffset(ZoneOffset.UTC);
    }

    private static SourceTaskPriorityDto priority(String importance) {
        return switch (importance) {
            case "high" -> SourceTaskPriorityDto.HIGH;
            case "low" -> SourceTaskPriorityDto.LOW;
            default -> SourceTaskPriorityDto.NORMAL;
        };
    }

    private static String text(String value, String fallback) {
        var stripped = value.strip();
        return stripped.isEmpty() ? fallback : stripped;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
