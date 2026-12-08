package de.kirchrath.andy.source.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param sourceInput the entries the sources read (published) */
@ConfigurationProperties("app.kafka.topics")
public record SourceTopicProperties(String sourceInput) {
}
