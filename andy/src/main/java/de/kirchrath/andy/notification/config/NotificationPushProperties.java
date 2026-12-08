package de.kirchrath.andy.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param notifications the path below the topic of the tenant for the signals of changed notifications */
@ConfigurationProperties("app.websocket.paths")
public record NotificationPushProperties(String notifications) {
}
