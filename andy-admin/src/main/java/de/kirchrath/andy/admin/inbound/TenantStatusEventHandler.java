package de.kirchrath.andy.admin.inbound;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.admin.dto.andy.TenantStatusEventDto;
import de.kirchrath.andy.admin.services.TenantApplicationService;

/** Status of the tenants reported by andy; failures are retried via the retry topic and end up in the DLT. */
@Component
public class TenantStatusEventHandler {

    private final TenantApplicationService tenantApplicationService;

    public TenantStatusEventHandler(TenantApplicationService tenantApplicationService) {
        this.tenantApplicationService = tenantApplicationService;
    }

    @KafkaListener(
            topics = "${app.kafka.topics.tenant-status}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.tenant-status}")
    public void handle(TenantStatusEventDto event) {
        tenantApplicationService.applyStatus(event);
    }
}
