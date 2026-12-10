package de.kirchrath.andy.notification.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** {@code subjectId} is the thing to fix (for a source to connect again its id), {@code text} its name. */
public record NotificationDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) NotificationKindDto kind,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID subjectId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String text,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) OffsetDateTime createdDate) {
}
