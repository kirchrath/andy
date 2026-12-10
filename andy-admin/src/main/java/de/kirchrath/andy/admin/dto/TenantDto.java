package de.kirchrath.andy.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record TenantDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TenantDataDto data,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit) {
}
