package de.kirchrath.andy.target.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param timeout     how long connecting to a target and writing to it may take
 * @param sender      whether this instance sends the elements to the targets (every interval)
 * @param maxPerRun   how many elements are sent to a target at once, the rest at the next run
 * @param backoffBase the wait after a failed try is this times 2 to the power of the failed tries in a row
 * @param backoffMax  the longest wait after a failed try
 * @param publicUrl   the address of Andy, in the link of every transferred element
 */
@ConfigurationProperties("app.target")
public record TargetProperties(Duration timeout, boolean sender, int maxPerRun, Duration backoffBase, Duration backoffMax,
        String publicUrl) {
}
