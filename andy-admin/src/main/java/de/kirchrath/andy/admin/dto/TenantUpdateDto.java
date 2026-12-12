package de.kirchrath.andy.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record TenantUpdateDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 100) @NotBlank @Size(max = 100) String name,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Positive Long maxFileSizeBytes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean ollamaAllowed,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 2000) @Size(max = 2000) String note,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long version) {
}
