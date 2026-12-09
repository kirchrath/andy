package de.kirchrath.andy.document.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

/**
 * @param maxSize          the largest file a tenant may store (the default; the operator can set another limit per tenant in andy-admin)
 * @param stagingRetention how long the PDF files of emails wait for an invoice or contract before they are removed
 * @param cleaner          whether this instance removes them (every interval)
 * @param cleanInterval    how often it does
 */
@ConfigurationProperties("app.document")
public record DocumentProperties(DataSize maxSize, Duration stagingRetention, boolean cleaner, Duration cleanInterval) {
}
