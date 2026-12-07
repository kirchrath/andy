package de.kirchrath.andy.tenant.inbound;

import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.ActiveTenants;
import de.kirchrath.andy.platform.api.TenantAvailability;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

/** Answers from the register whether a tenant exists and is not locked; asked for every request and event. */
@Component
public class RegisterActiveTenants implements ActiveTenants {

    private final TenantApplicationService applicationService;
    private final TenantContext context;

    public RegisterActiveTenants(TenantApplicationService applicationService, TenantContext context) {
        this.applicationService = applicationService;
        this.context = context;
    }

    @Override
    public TenantAvailability availability(UUID tenantId) {
        return context.callGlobal(() -> applicationService.availability(tenantId));
    }
}
