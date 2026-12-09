package de.kirchrath.andy.ask.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** {@code title} is empty until the first question is asked. */
public record AskConversationDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) OffsetDateTime createdDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) OffsetDateTime lastModifiedDate) {
}
