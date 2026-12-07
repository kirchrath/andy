package de.kirchrath.andy.tenant.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.tenant.dto.admin.TenantEventDto;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

/** The state of the tenants in andy-admin; the events have no tenant of their own, so the handler runs globally. */
@Component
public class AdminTenantEventHandler {

    private final TenantApplicationService applicationService;

    public AdminTenantEventHandler(TenantApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.admin-tenant}",
            retryTopic = "${app.kafka.topics.admin-tenant-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.admin-tenant}",
            global = true)
    public void handle(TenantEventDto event) {
        applicationService.apply(event);
    }
}
