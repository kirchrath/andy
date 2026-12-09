package de.kirchrath.andy.ask.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** An element or project as the questions read it; {@code startsAt} and {@code endsAt} are the point in time it belongs to. */
public record AskItemDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AskKindDto kind,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String body,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean active,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime startsAt,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime endsAt,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID projectId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<String> tags) {
}
