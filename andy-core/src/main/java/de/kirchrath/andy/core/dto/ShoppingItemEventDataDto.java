package de.kirchrath.andy.core.dto;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record ShoppingItemEventDataDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank String name,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) BigDecimal quantity,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String unit,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String category,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String note) {
}
