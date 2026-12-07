package de.kirchrath.andy.tenant.api;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Published on {@code andy_tenant_status} after a tenant was set up, failed, was requested for deletion by an owner or
 * was deleted; the key is the tenant id.
 */
public record TenantStatusEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TenantStatusDto status) {
}
