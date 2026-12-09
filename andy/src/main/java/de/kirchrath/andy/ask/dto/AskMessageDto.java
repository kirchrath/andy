package de.kirchrath.andy.ask.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** {@code sources} lists the items that still exist. */
public record AskMessageDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AskRoleDto role,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String content,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AskSourceDto> sources,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) OffsetDateTime createdDate) {
}
