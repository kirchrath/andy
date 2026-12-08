package de.kirchrath.andy.notification.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(NotificationPushProperties.class)
public class NotificationConfig {
}
