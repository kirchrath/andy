package de.kirchrath.andy.document.inbound;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.document.services.DocumentApplicationService;
import de.kirchrath.andy.platform.api.ActiveTenantIds;
import de.kirchrath.andy.platform.api.TenantContext;

/** Every interval it removes the PDF files of emails that waited too long for an invoice or contract, for every tenant; a failing tenant does not hold up the others. */
@Component
@ConditionalOnProperty(name = "app.document.cleaner", havingValue = "true")
public class DocumentScheduler {

    private static final Logger LOG = LoggerFactory.getLogger(DocumentScheduler.class);

    private final ActiveTenantIds activeTenantIds;
    private final TenantContext context;
    private final DocumentApplicationService applicationService;

    public DocumentScheduler(ActiveTenantIds activeTenantIds, TenantContext context, DocumentApplicationService applicationService) {
        this.activeTenantIds = activeTenantIds;
        this.context = context;
        this.applicationService = applicationService;
    }

    @Scheduled(fixedDelayString = "${app.document.clean-interval}")
    public void clean() {
        for (var tenantId : activeTenantIds.activeIds()) {
            try {
                context.runInTenant(tenantId, applicationService::removeExpiredInputAttachments);
            } catch (RuntimeException e) {
                LOG.warn("Removing the expired files of emails of tenant {} failed, it is tried again", tenantId, e);
            }
        }
    }
}
