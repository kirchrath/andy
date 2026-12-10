package de.kirchrath.andy.tenant.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param tenantStatus the status of the tenants for andy-admin (published) */
@ConfigurationProperties("app.kafka.topics")
public record TenantTopicProperties(String tenantStatus) {
}
