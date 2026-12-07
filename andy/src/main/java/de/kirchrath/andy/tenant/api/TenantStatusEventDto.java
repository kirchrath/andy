package de.kirchrath.andy.tenant.api;

import java.util.UUID;

/** Published on {@code andy_tenant_status} after a tenant was set up, failed or was deleted; the key is the tenant id. */
public record TenantStatusEventDto(UUID id, TenantStatusDto status) {
}
