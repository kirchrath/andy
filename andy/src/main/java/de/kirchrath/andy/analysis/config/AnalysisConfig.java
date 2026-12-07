package de.kirchrath.andy.analysis.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(AiTestProperties.class)
public class AnalysisConfig {
}
