package de.kirchrath.andy.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record TenantEventDataDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long maxFileSizeBytes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean ollamaAllowed,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TenantStatusDto status) {
}
