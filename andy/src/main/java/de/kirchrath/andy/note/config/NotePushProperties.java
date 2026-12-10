package de.kirchrath.andy.note.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param notes the path below the topic of the tenant for the signals of changed notes */
@ConfigurationProperties("app.websocket.paths")
public record NotePushProperties(String notes) {
}
