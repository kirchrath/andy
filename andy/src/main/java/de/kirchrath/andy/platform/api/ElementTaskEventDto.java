package de.kirchrath.andy.platform.api;

import java.time.OffsetDateTime;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The task that belongs to an element (the cancellation of a contract, the payment of an invoice); sent to the {@code task} module.
 * {@code id} is the id of the task (always the same for an element, so a repeated delivery or a changed date updates the one task),
 * {@code sourceId} the id of the element, {@code triggeredBy} the member the task belongs to. {@code closed}: there is nothing to do
 * any more, so the task is done.
 */
public record ElementTaskEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID sourceId,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String triggeredBy,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String description,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime dueDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean closed) {
}
