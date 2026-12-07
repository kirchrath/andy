package de.kirchrath.andy.admin.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param tenantStatus      status of the tenants reported by andy (consumed)
 * @param tenantStatusRetry retry topic for failed status events of andy
 * @param dlt               dead letter topic of andy-admin
 * @param tenant            state of the tenants for andy (published)
 */
@ConfigurationProperties("app.kafka.topics")
public record TopicProperties(String tenantStatus, String tenantStatusRetry, String dlt, String tenant) {
}
