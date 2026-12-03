package de.kirchrath.andy.contract.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

public record ContractDataDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String counterparty,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime startDate,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime endDate,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime cancellationDeadline,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String description,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ContractStatusDto status,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime cancelledDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ContractSourceDto source,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID sourceId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LifeAreaDto area,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID projectId,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) ElementOriginDto origin,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean edited,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<String> tags) {
}
