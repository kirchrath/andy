package de.kirchrath.andy.document.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

/** @param maxSize the largest file a tenant may store (to be set per tenant by the operator, see TASK-29) */
@ConfigurationProperties("app.document")
public record DocumentProperties(DataSize maxSize) {
}
