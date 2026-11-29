package de.kirchrath.andy.kafka.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param alert messages of foreign dead letter topics as alerts (published)
 */
@ConfigurationProperties("app.kafka.topics")
public record TopicProperties(String alert) {
}
