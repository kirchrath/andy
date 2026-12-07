package de.kirchrath.andy.tenant.inbound;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.tenant.services.TenantApplicationService;

/** Brings the schemas of all active tenants up to date when andy has started. */
@Component
public class TenantStartupMigration {

    private final TenantApplicationService applicationService;

    public TenantStartupMigration(TenantApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void migrate() {
        applicationService.migrateActive();
    }
}
