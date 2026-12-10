package de.kirchrath.andy.admin.services;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class TenantDeletionScheduler {

    private final TenantApplicationService tenantApplicationService;

    public TenantDeletionScheduler(TenantApplicationService tenantApplicationService) {
        this.tenantApplicationService = tenantApplicationService;
    }

    @Scheduled(fixedDelayString = "${app.tenant.deletion-check-interval}")
    public void deleteExpiredTenants() {
        tenantApplicationService.deleteExpired();
    }
}
