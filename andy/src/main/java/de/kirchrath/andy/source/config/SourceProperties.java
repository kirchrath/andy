package de.kirchrath.andy.source.config;

import java.time.Duration;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param poller       whether this instance reads the sources (every interval)
 * @param failuresUntilNotification how many reads of a source may fail one after the other before the member is told (a
 *                                  failed sign-in tells at once)
 * @param maxPerPoll   how many emails are taken from a source at once, the rest at the next poll
 * @param maxTextLength longest text of an email that is analyzed
 * @param timeout      how long connecting and reading may take
 * @param backoffBase  the wait after a failed read is this times 2 to the power of the failures in a row
 * @param backoffMax   the longest wait after a failure or a rate limit
 * @param calendarFullReadInterval how often a CalDAV calendar is read as a whole (without its sync token), so series are resolved
 *                                 again and the instances of a later time appear
 * @param session      more properties of the mail session, e.g. {@code mail.imaps.ssl.trust} for a test server
 */
@ConfigurationProperties("app.source")
public record SourceProperties(boolean poller, int failuresUntilNotification, int maxPerPoll, int maxTextLength, Duration timeout,
        Duration backoffBase, Duration backoffMax, Duration calendarFullReadInterval, Map<String, String> session) {
}
