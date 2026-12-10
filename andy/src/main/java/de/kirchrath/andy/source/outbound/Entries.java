package de.kirchrath.andy.source.outbound;

import java.time.LocalDate;
import java.time.ZoneId;

/** What the readers of the calendars of Google and Microsoft have in common. */
final class Entries {

    private Entries() {
    }

    /**
     * An all-day event: it starts at 00:00 of the first day and ends on the last day; {@code endExclusive} is the day after
     * the last one, as the providers give it. One day long has no end.
     */
    static CalendarEntry allDay(String key, String title, LocalDate start, LocalDate endExclusive, String location,
            String description, ZoneId zone) {
        var last = endExclusive.minusDays(1);
        return new CalendarEntry.Event(key, title, start.atStartOfDay(zone).toOffsetDateTime(),
                last.isAfter(start) ? last.atStartOfDay(zone).toOffsetDateTime() : null, true, location, description);
    }
}
