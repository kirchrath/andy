package de.kirchrath.andy.project.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param project the full state of the projects after every change (published) */
@ConfigurationProperties("app.kafka.topics")
public record ProjectTopicProperties(String project) {
}
