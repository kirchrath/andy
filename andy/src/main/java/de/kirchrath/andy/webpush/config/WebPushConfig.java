package de.kirchrath.andy.webpush.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import de.kirchrath.andy.platform.api.ServerEdition;

@Configuration
@ServerEdition
@EnableConfigurationProperties(WebPushProperties.class)
public class WebPushConfig {
}
