package de.kirchrath.andy.tenant.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({TenantProperties.class, TenantTopicProperties.class})
public class TenantConfig {
}
