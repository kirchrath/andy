package de.kirchrath.andy.analysis.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param prompt  what the connection test asks the provider
 * @param timeout how long the connection test waits for the answer
 */
@ConfigurationProperties("app.ai-test")
public record AiTestProperties(String prompt, Duration timeout) {
}
