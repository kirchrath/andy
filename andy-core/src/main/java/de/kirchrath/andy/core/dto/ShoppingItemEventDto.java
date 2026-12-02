package de.kirchrath.andy.core.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

public record ShoppingItemEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LifeAreaDto area,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID projectId,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) ElementOriginDto origin,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ShoppingItemEventDataDto data) implements ElementEventDto {
}
