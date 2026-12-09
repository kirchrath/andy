package de.kirchrath.andy.tenant.inbound;

import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.LocalEdition;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

/** The first start of the local edition creates the tenant "Persönlich", so the user has one to work in. */
@LocalEdition
@Component
public class LocalStartTenant {

    static final String NAME = "Persönlich";

    private final TenantApplicationService applicationService;

    public LocalStartTenant(TenantApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    /** Creates the tenant if the register is empty; to be called in the global context after the migration. */
    public void ensure() {
        if (applicationService.count() == 0) {
            applicationService.createLocal(UUID.randomUUID(), NAME);
        }
    }
}
