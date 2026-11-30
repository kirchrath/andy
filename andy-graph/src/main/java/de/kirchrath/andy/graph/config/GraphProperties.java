package de.kirchrath.andy.graph.config;

import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param timeZone the zone that decides on which day a date-time lies, e.g. the due date of a task
 */
@ConfigurationProperties("app.graph")
public record GraphProperties(ZoneId timeZone) {
}
