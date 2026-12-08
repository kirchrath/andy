package de.kirchrath.andy.graph.inbound;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.graph.config.GraphProperties;
import de.kirchrath.andy.graph.services.GraphApplicationService;
import de.kirchrath.andy.platform.api.ActiveTenantIds;
import de.kirchrath.andy.platform.api.TenantContext;

/** At the start, builds the graph of every tenant whose graph is empty from the data of the modules; a failing tenant does not hold up the others. */
@Component
public class GraphRebuildRunner implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(GraphRebuildRunner.class);

    private final GraphProperties properties;
    private final ActiveTenantIds activeTenantIds;
    private final TenantContext context;
    private final GraphApplicationService applicationService;

    public GraphRebuildRunner(GraphProperties properties, ActiveTenantIds activeTenantIds, TenantContext context,
            GraphApplicationService applicationService) {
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
                LOG.warn("Building the graph of tenant {} failed", tenantId, e);
            }
        }
    }
}
