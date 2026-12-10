package de.kirchrath.andy.webpush.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param subject the contact of the sender that the push services get with every message (an https address or {@code mailto:})
 * @param ttl     how long a push service keeps a message for a device that is offline
 */
@ConfigurationProperties("app.web-push")
public record WebPushProperties(String subject, Duration ttl) {
}
