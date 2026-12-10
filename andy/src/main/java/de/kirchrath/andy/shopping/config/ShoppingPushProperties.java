package de.kirchrath.andy.shopping.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param shopping the path below the topic of the tenant for the signals of changed items */
@ConfigurationProperties("app.websocket.paths")
public record ShoppingPushProperties(String shopping) {
}
