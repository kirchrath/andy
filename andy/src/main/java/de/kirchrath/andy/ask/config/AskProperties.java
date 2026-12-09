package de.kirchrath.andy.ask.config;

import java.time.Duration;
import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

/**
 * @param timeZone       the zone that decides on which day a date lies (the start of a contract or invoice day) and which days a question means
 * @param rebuildOnStart whether the start builds the items of every tenant whose items are empty from the data of the modules
 * @param prompt         the system prompt of the questions; {@code {today}}, {@code {zone}} and {@code {language}} are filled in
 * @param timeout        how long the AI may take for one answer
 * @param historySize    how many earlier messages of the conversation go along with a question
 */
@ConfigurationProperties("app.ask")
public record AskProperties(ZoneId timeZone, boolean rebuildOnStart, Resource prompt, Duration timeout, int historySize) {
}
