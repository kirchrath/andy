package de.kirchrath.andy.shopping.dto;

import de.kirchrath.andy.platform.api.AuditDto;
import de.kirchrath.andy.shopping.api.ShoppingItemDataDto;
import io.swagger.v3.oas.annotations.media.Schema;

public record ShoppingItemDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) java.util.UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ShoppingItemDataDto data,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit) {
}
