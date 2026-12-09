package de.kirchrath.andy.document.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

/** @param maxSize the largest file a tenant may store (the default; the operator can set another limit per tenant in andy-admin) */
@ConfigurationProperties("app.document")
public record DocumentProperties(DataSize maxSize) {
}
