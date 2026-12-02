package de.kirchrath.andy.core.dto;

import java.time.OffsetDateTime;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record ContractEventDataDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank String counterparty,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank String title,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime startDate,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime endDate,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime cancellationDeadline,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String description,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) List<String> tags) {
}
