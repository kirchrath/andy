package de.kirchrath.andy.contract.inbound;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.contract.services.ContractApplicationService;
import de.kirchrath.andy.platform.api.ActiveTenantIds;
import de.kirchrath.andy.platform.api.TenantContext;

/** Every interval it sends the tasks to cancel again for every tenant, so the task of a renewed term appears; a failing tenant does not hold up the others. */
@Component
@ConditionalOnProperty(name = "app.contract.refresher", havingValue = "true")
public class ContractScheduler {

    private static final Logger LOG = LoggerFactory.getLogger(ContractScheduler.class);

    private final ActiveTenantIds activeTenantIds;
    private final TenantContext context;
    private final ContractApplicationService applicationService;

    public ContractScheduler(ActiveTenantIds activeTenantIds, TenantContext context, ContractApplicationService applicationService) {
        this.activeTenantIds = activeTenantIds;
        this.context = context;
        this.applicationService = applicationService;
    }

    @Scheduled(fixedDelayString = "${app.contract.refresh-interval}")
    public void refresh() {
        for (var tenantId : activeTenantIds.activeIds()) {
            try {
                context.runInTenant(tenantId, applicationService::refreshTasks);
            } catch (RuntimeException e) {
                LOG.warn("Refreshing the tasks to cancel contracts of tenant {} failed, it is tried again", tenantId, e);
            }
        }
    }
}
