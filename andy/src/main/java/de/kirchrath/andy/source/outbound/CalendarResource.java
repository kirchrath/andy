package de.kirchrath.andy.source.outbound;

/** An entry of a calendar: its address on the server and its iCalendar text. */
public record CalendarResource(String href, String calendarData) {
}
