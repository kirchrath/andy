package de.kirchrath.andy.platform.tenancy;

import java.util.List;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.security.autoconfigure.web.servlet.SecurityFilterProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;

import de.kirchrath.andy.platform.api.ActiveTenants;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.config.TenancyProperties;
import de.kirchrath.andy.platform.security.AndySecurityAutoConfiguration;

/**
 * The tenant of each request, from its path. It runs right after the security filters, so the user is known; it needs the
 * tenant register ({@link ActiveTenants}).
 */
@AutoConfiguration(after = AndySecurityAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnBean(ActiveTenants.class)
public class TenancyAutoConfiguration {

    @Bean
    @ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "server", matchIfMissing = true)
    TenantMemberships jwtTenantMemberships(TenancyProperties properties) {
        return new JwtTenantMemberships(properties.claim());
    }

    @Bean
    @ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
    TenantMemberships localTenantMemberships() {
        return new LocalTenantMemberships();
    }

    @Bean
    FilterRegistrationBean<TenantFilter> tenantFilter(
            TenantMemberships memberships, ActiveTenants activeTenants, TenantContext context) {
        var registration = new FilterRegistrationBean<>(new TenantFilter(
                List.of(AndySecurityAutoConfiguration.OPEN_PATHS), memberships, activeTenants, context));
        registration.setOrder(SecurityFilterProperties.DEFAULT_FILTER_ORDER + 1);
        return registration;
    }
}
