package de.kirchrath.andy.admin.inbound;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.admin.dto.andy.TenantStatusEventDto;
import de.kirchrath.andy.admin.services.CurrentUser;
import de.kirchrath.andy.admin.services.TenantApplicationService;

/**
 * Status of the tenants reported by andy, applied for the user of the event (header {@code andy-user}); failures are
 * retried via the retry topic and end up in the DLT.
 */
@Component
public class TenantStatusEventHandler {

    private final TenantApplicationService tenantApplicationService;
    private final CurrentUser currentUser;

    public TenantStatusEventHandler(TenantApplicationService tenantApplicationService, CurrentUser currentUser) {
        this.tenantApplicationService = tenantApplicationService;
        this.currentUser = currentUser;
    }

    @KafkaListener(
            topics = "${app.kafka.topics.tenant-status}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.tenant-status}")
    public void handle(@Payload TenantStatusEventDto event,
            @Header(name = "${app.kafka.headers.user}", required = false) String user) {
        currentUser.runAs(user, () -> tenantApplicationService.applyStatus(event));
    }
}
