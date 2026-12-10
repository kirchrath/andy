package de.kirchrath.andy.tenant.inbound;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

/**
 * Brings the global schema and the schemas of all active tenants up to date at start, before the web server takes
 * requests. In the local edition the start tenant is created afterwards if there is none.
 */
@Component
public class TenantStartupMigration implements SmartInitializingSingleton {

    private final TenantApplicationService applicationService;
    private final TenantContext context;
    private final ObjectProvider<LocalStartTenant> startTenant;

    public TenantStartupMigration(TenantApplicationService applicationService, TenantContext context,
            ObjectProvider<LocalStartTenant> startTenant) {
        this.applicationService = applicationService;
        this.context = context;
        this.startTenant = startTenant;
    }

    @Override
    public void afterSingletonsInstantiated() {
        context.runGlobal(() -> {
            applicationService.migrateAll();
            startTenant.ifAvailable(LocalStartTenant::ensure);
        });
    }
}
