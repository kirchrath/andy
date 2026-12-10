package de.kirchrath.andy.target.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(TargetProperties.class)
public class TargetConfig {
}
