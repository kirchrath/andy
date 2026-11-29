package de.kirchrath.andy.kafka.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableConfigurationProperties({SourceProperties.class, TopicProperties.class, CorsProperties.class})
public class SchedulingConfig {
}
