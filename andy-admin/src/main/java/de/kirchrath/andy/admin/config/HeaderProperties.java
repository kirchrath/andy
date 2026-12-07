package de.kirchrath.andy.admin.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param user the header of an event with the {@code sub} of the user that caused it; missing without a user */
@ConfigurationProperties("app.kafka.headers")
public record HeaderProperties(String user) {
}
