package de.kirchrath.andy.tenant.inbound;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantDataKeys;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

/** Gives the wrapped data key of a tenant from the register; asked for every encryption. */
@Component
public class RegisterTenantDataKeys implements TenantDataKeys {

    private final TenantApplicationService applicationService;
    private final TenantContext context;

    public RegisterTenantDataKeys(TenantApplicationService applicationService, TenantContext context) {
        this.applicationService = applicationService;
        this.context = context;
    }

    @Override
    public Optional<String> wrappedDataKey(UUID tenantId) {
        return context.callGlobal(() -> applicationService.wrappedDataKey(tenantId));
    }
}
