package de.kirchrath.luna.project.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param project projects of luna-project (published)
 */
@ConfigurationProperties("app.kafka.topics")
public record TopicProperties(String project) {
}
