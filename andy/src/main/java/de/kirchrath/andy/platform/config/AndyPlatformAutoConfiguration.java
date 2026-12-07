package de.kirchrath.andy.platform.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import de.kirchrath.andy.platform.api.ActiveTenants;
import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.events.EventHandlerTenantInterceptor;
import de.kirchrath.andy.platform.events.EventHandlerTenantPostProcessor;
import de.kirchrath.andy.platform.events.EventTenant;
import de.kirchrath.andy.platform.tenancy.TenantSchemaDataSourcePostProcessor;

/**
 * Registers what every Andy module shares: the mode, the tenant context that chooses the schema of each connection and the
 * tenant of the events for their handlers.
 */
@AutoConfiguration
@EnableConfigurationProperties({AndyProperties.class, TenancyProperties.class})
public class AndyPlatformAutoConfiguration {

    @Bean
    TenantContext tenantContext(TenancyProperties properties) {
        return new TenantContext(properties.globalSchema());
    }

    @Bean
    CurrentUser currentUser() {
        return new CurrentUser();
    }

    @Bean
    EventTenant eventTenant() {
        return new EventTenant();
    }

    @Bean
    EventHandlerTenantInterceptor eventHandlerTenantInterceptor(
            TenantContext context, EventTenant eventTenant, ObjectProvider<ActiveTenants> activeTenants) {
        return new EventHandlerTenantInterceptor(context, eventTenant, activeTenants);
    }

    /** Static: a post processor is created before the other beans. */
    @Bean
    static TenantSchemaDataSourcePostProcessor tenantSchemaDataSourcePostProcessor(ObjectProvider<TenantContext> context) {
        return new TenantSchemaDataSourcePostProcessor(context);
    }

    /** Static: a post processor is created before the other beans. */
    @Bean
    static EventHandlerTenantPostProcessor eventHandlerTenantPostProcessor(
            ObjectProvider<EventHandlerTenantInterceptor> interceptor) {
        return new EventHandlerTenantPostProcessor(interceptor);
    }
}
