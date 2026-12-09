package de.kirchrath.andy.analysis.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param timeout      how long one request for a page may take
 * @param maxBytes     how much of a page is read; the rest is ignored
 * @param maxRedirects how many redirects are followed (each one is checked like the first address)
 */
@ConfigurationProperties("app.analysis-page")
public record AnalysisPageProperties(Duration timeout, int maxBytes, int maxRedirects) {
}
