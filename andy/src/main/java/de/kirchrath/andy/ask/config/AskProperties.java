package de.kirchrath.andy.ask.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param timeZone       the zone that decides on which day a date lies (the start of a contract or invoice day) and which days a question means
 * @param rebuildOnStart whether the start builds the items of every tenant whose items are empty from the data of the modules
 */
@ConfigurationProperties("app.ask")
public record AskProperties(java.time.ZoneId timeZone, boolean rebuildOnStart) {
}
