package de.kirchrath.andy.analysis.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableConfigurationProperties({AiTestProperties.class, AnalysisPushProperties.class, AnalysisProperties.class, AnalysisPageProperties.class,
        AnalysisTopicProperties.class})
public class AnalysisConfig {
}
