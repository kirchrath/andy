package de.kirchrath.andy.task.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param task the full state of the tasks after every change (published) */
@ConfigurationProperties("app.kafka.topics")
public record TaskTopicProperties(String task) {
}
