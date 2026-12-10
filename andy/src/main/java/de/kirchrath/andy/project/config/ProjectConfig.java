package de.kirchrath.andy.project.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({ProjectTopicProperties.class, ProjectPushProperties.class})
public class ProjectConfig {
}
