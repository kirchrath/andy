package de.kirchrath.andy.platform.events;

import java.util.Optional;
import java.util.UUID;

/**
 * The tenant of the event being handled on this thread, as its header carries it; set by the event bus around the call of
 * a handler and turned into the tenant context by {@link EventHandlerTenantInterceptor}.
 */
public class EventTenant {

    private final ThreadLocal<UUID> tenant = new ThreadLocal<>();

    public void set(UUID tenantId) {
        if (tenantId == null) {
            tenant.remove();
        } else {
            tenant.set(tenantId);
        }
    }

    public Optional<UUID> current() {
        return Optional.ofNullable(tenant.get());
    }

    public void clear() {
        tenant.remove();
    }
}
