package de.kirchrath.andy.shopping.dto;

import java.math.BigDecimal;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A new item entered by the user; its life area cannot be changed afterwards. */
public record ShoppingItemCreateDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull LifeAreaDto area,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 500) String name,
        @DecimalMin("0") BigDecimal quantity,
        @Size(max = 50) String unit,
        @Size(max = 200) String category,
        @Size(max = 2_000) String note,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID projectId) {
}
