package de.kirchrath.andy.analysis.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param inputs the path below the topic of the tenant for the signals of changed inputs */
@ConfigurationProperties("app.websocket.paths")
public record AnalysisPushProperties(String inputs) {
}
