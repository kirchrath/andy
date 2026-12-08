package de.kirchrath.andy.shopping.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** An item to add; an open item of the same text gets the {@code quantity} added instead. A missing quantity is 1. */
public record ShoppingItemCreateDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 200) String text,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Min(1) @Max(999) Integer quantity) {
}
