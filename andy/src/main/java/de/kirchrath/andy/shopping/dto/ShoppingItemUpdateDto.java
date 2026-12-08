package de.kirchrath.andy.shopping.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** New text and quantity of an item; {@code version} is the version the client read (optimistic locking). */
public record ShoppingItemUpdateDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 200) String text,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @Min(1) @Max(999) int quantity,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long version) {
}
