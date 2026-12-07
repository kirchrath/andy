package de.kirchrath.andy.task.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param tasks the path below the topic of the tenant for the signals of changed tasks */
@ConfigurationProperties("app.websocket.paths")
public record TaskPushProperties(String tasks) {
}
