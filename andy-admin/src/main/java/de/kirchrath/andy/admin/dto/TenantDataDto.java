package de.kirchrath.andy.admin.dto;

import java.time.OffsetDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

public record TenantDataDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long maxFileSizeBytes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean ollamaAllowed,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String ownerEmail,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String note,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TenantStatusDto status,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime deleteAfter) {
}
