package de.kirchrath.andy.platform.events.local;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings of the event bus of the local edition ({@code andy.events.*}).
 *
 * @param retries      how often a failing handler is tried again before the event goes to the dead letters (like the retry
 *                     topics of the server edition)
 * @param retryDelay   the wait between two attempts
 * @param pollInterval how long a handler waits for new events when it has none; a published event wakes it earlier
 */
@ConfigurationProperties("andy.events")
public record LocalEventBusProperties(
        @DefaultValue("10") int retries,
        @DefaultValue("10s") Duration retryDelay,
        @DefaultValue("1s") Duration pollInterval) {
}
