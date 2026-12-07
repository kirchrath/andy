package de.kirchrath.andy.analysis.inbound;

import java.util.ArrayList;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.services.InputAnalysisApplicationService;
import de.kirchrath.andy.platform.api.ActiveTenantIds;
import de.kirchrath.andy.platform.api.TenantContext;

/**
 * The planner: every interval it gives the due inputs of every tenant to the workers. The tenants take turns at the start, so
 * none is always last; a failing tenant does not hold up the others.
 */
@Component
@ConditionalOnProperty(name = "app.analysis.planner", havingValue = "true")
public class AnalysisScheduler {

    private static final Logger LOG = LoggerFactory.getLogger(AnalysisScheduler.class);

    private final ActiveTenantIds activeTenantIds;
    private final TenantContext context;
    private final InputAnalysisApplicationService applicationService;
    private final AtomicInteger turn = new AtomicInteger();

    public AnalysisScheduler(ActiveTenantIds activeTenantIds, TenantContext context,
            InputAnalysisApplicationService applicationService) {
        this.activeTenantIds = activeTenantIds;
        this.context = context;
        this.applicationService = applicationService;
    }

    @Scheduled(fixedDelayString = "${app.analysis.plan-interval}")
    public void plan() {
        var tenantIds = new ArrayList<>(activeTenantIds.activeIds());
        if (tenantIds.isEmpty()) {
            return;
        }
        Collections.rotate(tenantIds, -Math.floorMod(turn.getAndIncrement(), tenantIds.size()));
        for (var tenantId : tenantIds) {
            try {
                context.runInTenant(tenantId, applicationService::plan);
            } catch (RuntimeException e) {
                LOG.warn("Planning the analysis of tenant {} failed, it is tried again", tenantId, e);
            }
        }
    }
}
