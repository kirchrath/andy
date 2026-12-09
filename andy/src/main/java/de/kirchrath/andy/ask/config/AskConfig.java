package de.kirchrath.andy.ask.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(AskProperties.class)
public class AskConfig {
}
