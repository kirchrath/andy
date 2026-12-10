package de.kirchrath.andy.platform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param mode the edition Andy runs as ({@code andy.mode}); the implementations of the event bus, the authentication and the
 *             configuration follow it
 */
@ConfigurationProperties("andy")
public record AndyProperties(@DefaultValue("server") AndyMode mode) {
}
