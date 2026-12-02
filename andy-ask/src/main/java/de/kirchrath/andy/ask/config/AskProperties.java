package de.kirchrath.andy.ask.config;

import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

/**
 * @param timeZone     the zone of the user: decides what "today" is and on which day a date-time lies
 * @param maxToolCalls the most tool calls the model may make for one question
 * @param maxResults   the most elements one search returns
 * @param maxTextLength the most characters of the text of an element that a search returns
 * @param maxHistory   the most messages of the conversation that go to the model, whatever the client sends
 * @param prompt       the system prompt; {@code {today}}, {@code {now}}, {@code {zone}} and {@code {area}} are replaced
 */
@ConfigurationProperties("app.ask")
public record AskProperties(
        ZoneId timeZone, int maxToolCalls, int maxResults, int maxTextLength, int maxHistory, Resource prompt) {
}
