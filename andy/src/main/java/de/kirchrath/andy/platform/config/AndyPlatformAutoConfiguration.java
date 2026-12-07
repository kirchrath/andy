package de.kirchrath.andy.platform.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.tenancy.TenantSchemaDataSourcePostProcessor;

/** Registers what every Andy module shares: the mode and the tenant context that chooses the schema of each connection. */
@AutoConfiguration
@EnableConfigurationProperties({AndyProperties.class, TenancyProperties.class})
public class AndyPlatformAutoConfiguration {

    @Bean
    TenantContext tenantContext(TenancyProperties properties) {
        return new TenantContext(properties.globalSchema());
    }

    /** Static: a post processor is created before the other beans. */
    @Bean
    static TenantSchemaDataSourcePostProcessor tenantSchemaDataSourcePostProcessor(ObjectProvider<TenantContext> context) {
        return new TenantSchemaDataSourcePostProcessor(context);
    }
}
