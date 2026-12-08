package de.kirchrath.andy.source.outbound;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.source.config.SourceOAuthProperties;
import de.kirchrath.andy.source.data.entity.SourceType;

/** Reads the events and the tasks of the main calendar of a Google or Microsoft account for a period. */
@Component
public class CalendarApis {

    private static final String GOOGLE_API = "https://www.googleapis.com";
    private static final String MICROSOFT_API = "https://graph.microsoft.com";

    private final GoogleCalendarClient google;
    private final MicrosoftCalendarClient microsoft;
    private final SourceOAuthProperties oauth;

    public CalendarApis(GoogleCalendarClient google, MicrosoftCalendarClient microsoft, SourceOAuthProperties oauth) {
        this.google = google;
        this.microsoft = microsoft;
        this.oauth = oauth;
    }

    /** The events that overlap the period (series as single events) and all tasks; only entries of the period count. */
    public CalendarContent read(SourceType type, String accessToken, LocalDate since, ZonedDateTime until, ZoneId zone) {
        var from = since.atStartOfDay(zone);
        var events = new ArrayList<CalendarEntry>();
        var tasks = new ArrayList<CalendarEntry>();
        if (type == SourceType.CALENDAR_GOOGLE) {
            var base = base(oauth, "google", GOOGLE_API);
            events.addAll(google.events(base, accessToken, from, until, zone));
            tasks.addAll(google.tasks(base, accessToken, from, zone));
        } else {
            var base = base(oauth, "microsoft", MICROSOFT_API);
            events.addAll(microsoft.events(base, accessToken, from, until, zone));
            tasks.addAll(microsoft.tasks(base, accessToken, from, zone));
        }
        return new CalendarContent(List.copyOf(events), List.copyOf(tasks));
    }

    /** The events and the tasks of an account, each read as a whole. */
    public record CalendarContent(List<CalendarEntry> events, List<CalendarEntry> tasks) {
    }

    static String base(SourceOAuthProperties oauth, String provider, String fallback) {
        var configured = oauth.providers() == null ? null : oauth.providers().get(provider);
        return configured == null || configured.apiUrl() == null ? fallback : configured.apiUrl();
    }
}
