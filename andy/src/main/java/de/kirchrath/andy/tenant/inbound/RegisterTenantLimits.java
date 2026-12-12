package de.kirchrath.andy.tenant.inbound;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantLimits;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

/** Gives the limits of a tenant from the register. */
@Component
public class RegisterTenantLimits implements TenantLimits {

    private final TenantApplicationService applicationService;
    private final TenantContext context;

    public RegisterTenantLimits(TenantApplicationService applicationService, TenantContext context) {
        this.applicationService = applicationService;
        this.context = context;
    }

    @Override
    public boolean ollamaAllowed(UUID tenantId) {
        return context.callGlobal(() -> applicationService.ollamaAllowed(tenantId));
    }

    @Override
    public Optional<Long> maxFileSizeBytes(UUID tenantId) {
        return context.callGlobal(() -> applicationService.maxFileSizeBytes(tenantId));
    }
}
