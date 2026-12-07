package de.kirchrath.andy.project.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param projects the path below the topic of the tenant for the signals of changed projects */
@ConfigurationProperties("app.websocket.paths")
public record ProjectPushProperties(String projects) {
}
