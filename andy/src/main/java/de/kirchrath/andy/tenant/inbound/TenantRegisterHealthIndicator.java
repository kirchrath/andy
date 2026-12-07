package de.kirchrath.andy.tenant.inbound;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

/**
 * The database check of the health endpoint: every connection needs a tenant context, so the check of Spring Boot is off
 * and this one reads the register in the global context.
 */
@Component("tenantRegister")
public class TenantRegisterHealthIndicator implements HealthIndicator {

    private final TenantApplicationService applicationService;
    private final TenantContext context;

    public TenantRegisterHealthIndicator(TenantApplicationService applicationService, TenantContext context) {
        this.applicationService = applicationService;
        this.context = context;
    }

    @Override
    public Health health() {
        return Health.up().withDetail("tenants", context.callGlobal(applicationService::count)).build();
    }
}
