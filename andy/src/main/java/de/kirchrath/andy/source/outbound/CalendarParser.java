package de.kirchrath.andy.source.outbound;

import java.io.IOException;
import java.io.StringReader;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.Temporal;
import java.time.temporal.TemporalAmount;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.source.api.SourceTaskPriorityDto;
import de.kirchrath.andy.source.exception.SourceFetchException;
import net.fortuna.ical4j.data.CalendarBuilder;
import net.fortuna.ical4j.data.ParserException;
import net.fortuna.ical4j.model.component.CalendarComponent;
import net.fortuna.ical4j.model.component.VEvent;
import net.fortuna.ical4j.model.component.VToDo;
import net.fortuna.ical4j.model.Period;
import net.fortuna.ical4j.model.Property;

/**
 * Turns the iCalendar text of an entry into events and tasks. Series are expanded into single events from the first day to
 * the end of the window; an instance that the series changed or cancelled is taken from its own component. A cancelled event
 * or task is left out, like one that is gone.
 */
@Component
public class CalendarParser {

    private static final String UID = "UID";
    private static final String SUMMARY = "SUMMARY";
    private static final String DESCRIPTION = "DESCRIPTION";
    private static final String STATUS = "STATUS";
    private static final String CANCELLED = "CANCELLED";
    private static final String UNTITLED = "(untitled)";

    /**
     * @param since  the first day that is read; events that end before it are left out
     * @param until  the end of the window in which series are expanded
     * @param zone   the zone of times without one and of all-day events
     */
    public List<CalendarEntry> parse(String calendarData, LocalDate since, ZonedDateTime until, ZoneId zone) {
        net.fortuna.ical4j.model.Calendar calendar;
        try {
            calendar = new CalendarBuilder().build(new StringReader(calendarData));
        } catch (IOException | ParserException e) {
            throw new SourceFetchException("An entry of the calendar cannot be read", e);
        }
        var entries = new ArrayList<CalendarEntry>();
        var from = since.atStartOfDay(zone);
        var overrides = new HashMap<String, VEvent>();
        var masters = new ArrayList<VEvent>();
        for (var component : calendar.getComponents()) {
            if (component instanceof VEvent event) {
                if (event.getRecurrenceId() == null) {
                    masters.add(event);
                } else {
                    overrides.put(uid(event) + "@" + key(event.getRecurrenceId().getDate(), zone), event);
                }
            } else if (component instanceof VToDo todo) {
                todo(todo, since, zone).ifPresent(entries::add);
            }
        }
        for (var master : masters) {
            events(master, from, until, zone, overrides).forEach(entries::add);
        }
        overrides.values().forEach(override -> event(override, uid(override) + "@" + key(start(override), zone), zone)
                .filter(event -> !endsBefore(event, from)).ifPresent(entries::add));
        return List.copyOf(entries);
    }

    /** The events of a master; the overrides it uses are removed from the map, the others stay (their series is unknown). */
    private List<CalendarEntry> events(VEvent master, ZonedDateTime from, ZonedDateTime until, ZoneId zone,
            Map<String, VEvent> overrides) {
        var uid = uid(master);
        var result = new ArrayList<CalendarEntry>();
        if (master.getProperty(Property.RRULE).isEmpty() && master.getProperty(Property.RDATE).isEmpty()) {
            event(master, uid + "@" + key(start(master), zone), zone).filter(event -> !endsBefore(event, from))
                    .ifPresent(result::add);
            return result;
        }
        Iterable<Period<Temporal>> periods = master.calculateRecurrenceSet(new Period<ZonedDateTime>(from, until));
        for (var period : periods) {
            var key = uid + "@" + key(period.getStart(), zone);
            var override = overrides.remove(key);
            if (override != null) {
                event(override, key, zone).ifPresent(result::add);
            } else {
                event(master, key, zone, period.getStart(), period.getEnd()).ifPresent(result::add);
            }
        }
        return result;
    }

    private Optional<CalendarEntry> event(VEvent component, String key, ZoneId zone) {
        return event(component, key, zone, start(component), end(component));
    }

    private Optional<CalendarEntry> event(VEvent component, String key, ZoneId zone, Temporal start, Temporal end) {
        if (isCancelled(component)) {
            return Optional.empty();
        }
        var allDay = start instanceof LocalDate;
        // An all-day event ends the day before the date of DTEND (which is exclusive); one day long has no end.
        var last = allDay && end instanceof LocalDate endDate && endDate.minusDays(1).isAfter((LocalDate) start)
                ? toOffset(endDate.minusDays(1), zone)
                : allDay ? null : end == null ? null : toOffset(end, zone);
        return Optional.of(new CalendarEntry.Event(key, text(component, SUMMARY, UNTITLED), toOffset(start, zone), last,
                allDay, text(component, Property.LOCATION, null), text(component, DESCRIPTION, null)));
    }

    private Optional<CalendarEntry> todo(VToDo component, LocalDate since, ZoneId zone) {
        if (isCancelled(component)) {
            return Optional.empty();
        }
        var completedAt = component.getProperty(Property.COMPLETED).map(Property::getValue).map(CalendarParser::instant);
        var completed = completedAt.isPresent()
                || component.getProperty(STATUS).map(Property::getValue).filter("COMPLETED"::equals).isPresent();
        if (completedAt.isPresent() && completedAt.get().isBefore(since.atStartOfDay(zone).toInstant())) {
            return Optional.empty();
        }
        var due = component.getProperty(Property.DUE).map(property -> toOffset(
                ((net.fortuna.ical4j.model.property.DateProperty<Temporal>) property).getDate(), zone)).orElse(null);
        return Optional.of(new CalendarEntry.Todo(uid(component), text(component, SUMMARY, UNTITLED),
                text(component, DESCRIPTION, null), due, priority(component), completed));
    }

    private static SourceTaskPriorityDto priority(CalendarComponent component) {
        var level = component.getProperty(Property.PRIORITY).map(Property::getValue).map(Integer::parseInt).orElse(0);
        if (level >= 1 && level <= 4) {
            return SourceTaskPriorityDto.HIGH;
        }
        return level >= 6 ? SourceTaskPriorityDto.LOW : SourceTaskPriorityDto.NORMAL;
    }

    private static boolean isCancelled(CalendarComponent component) {
        return component.getProperty(STATUS).map(Property::getValue).filter(CANCELLED::equals).isPresent();
    }

    private static boolean endsBefore(CalendarEntry entry, ZonedDateTime from) {
        var event = (CalendarEntry.Event) entry;
        var last = event.end() == null ? event.start() : event.end();
        return !last.plusDays(event.allDay() ? 1 : 0).isAfter(from.toOffsetDateTime());
    }

    private static String uid(CalendarComponent component) {
        return component.getProperty(UID).map(Property::getValue).orElse("");
    }

    private static String text(CalendarComponent component, String name, String fallback) {
        return component.getProperty(name).map(Property::getValue).filter(value -> !value.isBlank()).map(String::strip)
                .orElse(fallback);
    }

    private static Temporal start(VEvent event) {
        return event.getDateTimeStart().getDate();
    }

    /** DTEND, else the start plus DURATION, else none. */
    private static Temporal end(VEvent event) {
        var end = event.getDateTimeEnd();
        if (end != null) {
            return end.getDate();
        }
        var duration = event.getDuration();
        return duration == null ? null : start(event).plus((TemporalAmount) duration.getDuration());
    }

    /** The same moment gives the same key, in whatever zone it is written. */
    private static String key(Temporal temporal, ZoneId zone) {
        return temporal instanceof LocalDate date ? date.toString() : toOffset(temporal, zone).toInstant().toString();
    }

    private static OffsetDateTime toOffset(Temporal temporal, ZoneId zone) {
        return switch (temporal) {
            case LocalDate date -> date.atStartOfDay(zone).toOffsetDateTime();
            case LocalDateTime dateTime -> dateTime.atZone(zone).toOffsetDateTime();
            default -> OffsetDateTime.from(temporal).atZoneSameInstant(zone).toOffsetDateTime();
        };
    }

    private static Instant instant(String value) {
        return java.time.LocalDateTime.parse(value, java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"))
                .toInstant(java.time.ZoneOffset.UTC);
    }
}
