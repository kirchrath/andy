package de.kirchrath.andy.graph.config;

import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param timeZone       the zone that decides on which day a date-time lies, e.g. the due date of a task
 * @param rebuildOnStart whether the start builds the graph of every tenant whose graph is empty from the data of the modules
 */
@ConfigurationProperties("app.graph")
public record GraphProperties(ZoneId timeZone, boolean rebuildOnStart) {
}
