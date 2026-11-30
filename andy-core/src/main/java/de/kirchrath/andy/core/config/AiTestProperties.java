package de.kirchrath.andy.core.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param prompt  what the connection test of an AI setting asks the provider
 * @param timeout how long the test waits for the answer (the client of the provider retries a refused connection for minutes)
 */
@ConfigurationProperties("app.ai-test")
public record AiTestProperties(String prompt, Duration timeout) {
}
