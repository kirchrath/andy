package de.kirchrath.andy.source.outbound;

import java.time.OffsetDateTime;

import de.kirchrath.andy.source.api.SourceTaskPriorityDto;

/** What an entry of a calendar means for Andy; {@code key} tells it apart from the others of the same calendar. */
public sealed interface CalendarEntry {

    String key();

    /** @param end the last moment, for an all-day event the start of the last day; none for a moment */
    record Event(String key, String title, OffsetDateTime start, OffsetDateTime end, boolean allDay, String location,
            String description) implements CalendarEntry {
    }

    record Todo(String key, String title, String description, OffsetDateTime dueDate, SourceTaskPriorityDto priority,
            boolean completed) implements CalendarEntry {
    }
}
