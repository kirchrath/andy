package de.kirchrath.andy.source.inbound;

import java.util.ArrayList;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.ActiveTenantIds;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.source.services.SourcePollApplicationService;

/**
 * Reads the sources of every tenant every interval. The tenants take turns at the start, so none is always last; a failing
 * tenant does not hold up the others.
 */
@Component
@ConditionalOnProperty(name = "app.source.poller", havingValue = "true")
public class SourceScheduler {

    private static final Logger LOG = LoggerFactory.getLogger(SourceScheduler.class);

    private final ActiveTenantIds activeTenantIds;
    private final TenantContext context;
    private final SourcePollApplicationService applicationService;
    private final AtomicInteger turn = new AtomicInteger();

    public SourceScheduler(ActiveTenantIds activeTenantIds, TenantContext context,
            SourcePollApplicationService applicationService) {
        this.activeTenantIds = activeTenantIds;
        this.context = context;
        this.applicationService = applicationService;
    }

    @Scheduled(fixedDelayString = "${app.source.poll-interval}")
    public void poll() {
        var tenantIds = new ArrayList<>(activeTenantIds.activeIds());
        if (tenantIds.isEmpty()) {
            return;
        }
        Collections.rotate(tenantIds, -Math.floorMod(turn.getAndIncrement(), tenantIds.size()));
        for (var tenantId : tenantIds) {
            try {
                context.runInTenant(tenantId, applicationService::poll);
            } catch (RuntimeException e) {
                LOG.warn("Reading the sources of tenant {} failed, it is tried again", tenantId, e);
            }
        }
    }
}
