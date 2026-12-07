package de.kirchrath.andy.admin.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param defaultMaxFileSizeBytes the largest file a member of a new tenant may upload, unless the operator gives one
 * @param deletionDelay how long a tenant stays locked after its deletion was requested, before it is deleted
 */
@ConfigurationProperties("app.tenant")
public record TenantProperties(long defaultMaxFileSizeBytes, Duration deletionDelay) {
}
