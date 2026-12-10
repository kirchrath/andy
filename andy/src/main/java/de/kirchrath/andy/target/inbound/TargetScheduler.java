package de.kirchrath.andy.target.inbound;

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
import de.kirchrath.andy.target.services.TargetSyncApplicationService;

/**
 * Sends the elements to the targets of every tenant every interval. The tenants take turns at the start, so none is always last; a failing
 * tenant does not hold up the others.
 */
@Component
@ConditionalOnProperty(name = "app.target.sender", havingValue = "true")
public class TargetScheduler {

    private static final Logger LOG = LoggerFactory.getLogger(TargetScheduler.class);

    private final ActiveTenantIds activeTenantIds;
    private final TenantContext context;
    private final TargetSyncApplicationService applicationService;
    private final AtomicInteger turn = new AtomicInteger();

    public TargetScheduler(ActiveTenantIds activeTenantIds, TenantContext context,
            TargetSyncApplicationService applicationService) {
        this.activeTenantIds = activeTenantIds;
        this.context = context;
        this.applicationService = applicationService;
    }

    @Scheduled(fixedDelayString = "${app.target.send-interval}")
    public void send() {
        var tenantIds = new ArrayList<>(activeTenantIds.activeIds());
        if (tenantIds.isEmpty()) {
            return;
        }
        Collections.rotate(tenantIds, -Math.floorMod(turn.getAndIncrement(), tenantIds.size()));
        for (var tenantId : tenantIds) {
            try {
                context.runInTenant(tenantId, applicationService::send);
            } catch (RuntimeException e) {
                LOG.warn("Sending to the targets of tenant {} failed, it is tried again", tenantId, e);
            }
        }
    }
}
