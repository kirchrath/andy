package de.kirchrath.andy.target.converter;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.target.dto.TargetElement;
import de.kirchrath.andy.target.dto.TargetPriority;


/**
 * Makes the iCalendar text (RFC 5545) of an element: a VEVENT for an appointment, a VTODO for a task. The UID is the id of the
 * element, so a repeated transfer overwrites instead of duplicating. The link to Andy is the URL and ends the description.
 */
@Component
public class TargetCalendarConverter {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final int LINE_OCTETS = 75;

    /** The iCalendar text of the element: a VEVENT if it has a start, otherwise a VTODO. */
    public String toContent(TargetElement element) {
        return element.start() == null ? todo(element) : event(element);
    }

    private String event(TargetElement element) {
        var lines = new Lines("VEVENT", element.id(), element.version(), element.title());
        if (element.allDay()) {
            var zone = ZoneId.systemDefault();
            var first = element.start().atZoneSameInstant(zone).toLocalDate();
            var last = element.end() == null ? first : element.end().atZoneSameInstant(zone).toLocalDate();
            lines.add("DTSTART;VALUE=DATE:" + DATE.format(first));
            lines.add("DTEND;VALUE=DATE:" + DATE.format(last.plusDays(1)));
        } else {
            lines.add("DTSTART:" + utc(element.start()));
            if (element.end() != null) {
                lines.add("DTEND:" + utc(element.end()));
            }
        }
        lines.text("LOCATION", element.location());
        lines.add("STATUS:" + (element.cancelled() ? "CANCELLED" : "CONFIRMED"));
        return lines.finish(element.description(), element.link());
    }

    /** Critical is the highest priority of the target and also gets the category {@code critical}. */
    private String todo(TargetElement element) {
        var lines = new Lines("VTODO", element.id(), element.version(), element.title());
        if (element.due() != null) {
            lines.add("DUE:" + utc(element.due()));
        }
        lines.add("PRIORITY:" + priority(element.priority()));
        if (element.priority() == TargetPriority.CRITICAL) {
            lines.add("CATEGORIES:critical");
        }
        if (element.done()) {
            lines.add("STATUS:COMPLETED");
            if (element.doneDate() != null) {
                lines.add("COMPLETED:" + utc(element.doneDate()));
            }
        } else {
            lines.add("STATUS:NEEDS-ACTION");
        }
        return lines.finish(element.description(), element.link());
    }

    private static int priority(TargetPriority priority) {
        return switch (priority) {
            case CRITICAL -> 1;
            case HIGH -> 3;
            case NORMAL -> 5;
            case LOW -> 9;
        };
    }

    private static String utc(OffsetDateTime time) {
        return DATE_TIME.format(time.withOffsetSameInstant(ZoneOffset.UTC));
    }

    /** The lines of one component; text values are escaped and every line folded to 75 octets. */
    private static final class Lines {

        private final StringBuilder out = new StringBuilder("BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//Andy//Targets//EN\r\n");
        private final String component;

        Lines(String component, java.util.UUID id, Long sequence, String title) {
            this.component = component;
            out.append("BEGIN:").append(component).append("\r\n");
            add("UID:" + id + "@andy");
            add("SEQUENCE:" + sequence);
            add("SUMMARY:" + escape(title));
        }

        void add(String line) {
            var bytes = line.getBytes(StandardCharsets.UTF_8);
            var from = 0;
            var limit = LINE_OCTETS;
            while (bytes.length - from > limit) {
                var to = from + limit;
                while ((bytes[to] & 0xC0) == 0x80) {
                    to--;
                }
                out.append(new String(bytes, from, to - from, StandardCharsets.UTF_8)).append("\r\n ");
                from = to;
                limit = LINE_OCTETS - 1;
            }
            out.append(new String(bytes, from, bytes.length - from, StandardCharsets.UTF_8)).append("\r\n");
        }

        void text(String name, String value) {
            if (value != null && !value.isBlank()) {
                add(name + ":" + escape(value));
            }
        }

        String finish(String description, String link) {
            var text = description == null || description.isBlank() ? link : description.strip() + "\n\n" + link;
            add("DESCRIPTION:" + escape(text));
            add("URL:" + link);
            return out.append("END:").append(component).append("\r\nEND:VCALENDAR\r\n").toString();
        }

        private static String escape(String value) {
            return value.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\r\n", "\n")
                    .replace("\r", "\n").replace("\n", "\\n");
        }
    }
}
