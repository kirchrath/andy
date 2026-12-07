package de.kirchrath.andy.tenant.inbound;

import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

/**
 * Brings the global schema and the schemas of all active tenants up to date at start, before the web server takes
 * requests.
 */
@Component
public class TenantStartupMigration implements SmartInitializingSingleton {

    private final TenantApplicationService applicationService;
    private final TenantContext context;

    public TenantStartupMigration(TenantApplicationService applicationService, TenantContext context) {
        this.applicationService = applicationService;
        this.context = context;
    }

    @Override
    public void afterSingletonsInstantiated() {
        context.runGlobal(applicationService::migrateAll);
    }
}
