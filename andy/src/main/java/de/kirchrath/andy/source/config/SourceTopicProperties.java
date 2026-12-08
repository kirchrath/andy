package de.kirchrath.andy.source.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param sourceInput       the emails the sources read (published)
 * @param sourceAppointment the appointments the calendar sources read (published)
 * @param sourceTask        the tasks the calendar sources read (published)
 */
@ConfigurationProperties("app.kafka.topics")
public record SourceTopicProperties(String sourceInput, String sourceAppointment, String sourceTask) {
}
