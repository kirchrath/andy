package de.kirchrath.andy.core.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param prompt what the connection test of an AI setting asks the provider */
@ConfigurationProperties("app.ai-test")
public record AiTestProperties(String prompt) {
}
