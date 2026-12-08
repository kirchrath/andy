package de.kirchrath.andy.source.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableConfigurationProperties({SourceProperties.class, SourceTopicProperties.class, SourceOAuthProperties.class})
public class SourceConfig {
}
