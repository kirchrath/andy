package de.kirchrath.andy.mail.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param email emails fetched by andy-mail (published)
 */
@ConfigurationProperties("app.kafka.topics")
public record TopicProperties(String email) {
}
