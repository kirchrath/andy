package de.kirchrath.andy.ask.inbound;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.ask.config.AskProperties;
import de.kirchrath.andy.ask.services.AskApplicationService;
import de.kirchrath.andy.platform.api.ActiveTenantIds;
import de.kirchrath.andy.platform.api.TenantContext;

/** At the start, builds the items of every tenant whose items are empty from the data of the modules; a failing tenant does not hold up the others. */
@Component
public class AskRebuildRunner implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(AskRebuildRunner.class);

    private final AskProperties properties;
    private final ActiveTenantIds activeTenantIds;
    private final TenantContext context;
    private final AskApplicationService applicationService;

    public AskRebuildRunner(AskProperties properties, ActiveTenantIds activeTenantIds, TenantContext context,
            AskApplicationService applicationService) {
        this.properties = properties;
        this.activeTenantIds = activeTenantIds;
        this.context = context;
        this.applicationService = applicationService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.rebuildOnStart()) {
            return;
        }
        for (var tenantId : activeTenantIds.activeIds()) {
            try {
                context.runInTenant(tenantId, applicationService::rebuildIfEmpty);
            } catch (RuntimeException e) {
                LOG.warn("Building the items for the questions of tenant {} failed", tenantId, e);
            }
        }
    }
}
