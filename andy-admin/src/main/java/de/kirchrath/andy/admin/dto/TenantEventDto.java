package de.kirchrath.andy.admin.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** The full state of a tenant after each change, as andy needs it; the key is the tenant id. */
public record TenantEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TenantEventDataDto data) {
}
