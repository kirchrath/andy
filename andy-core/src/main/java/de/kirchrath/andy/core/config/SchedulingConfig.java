package de.kirchrath.andy.core.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableConfigurationProperties({ClassificationProperties.class, TopicProperties.class, PromptProperties.class})
public class SchedulingConfig {
}
