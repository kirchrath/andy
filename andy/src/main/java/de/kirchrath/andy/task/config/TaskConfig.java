package de.kirchrath.andy.task.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({TaskTopicProperties.class, TaskPushProperties.class})
public class TaskConfig {
}
