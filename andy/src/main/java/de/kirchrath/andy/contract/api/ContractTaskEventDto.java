package de.kirchrath.andy.contract.api;

import java.time.OffsetDateTime;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The task to cancel a contract in time; sent to the {@code task} module. {@code id} is the id of the task (always the same for a
 * contract, so a repeated delivery or a changed date updates the one task), {@code triggeredBy} the member the task belongs to.
 * {@code closed}: there is nothing to cancel any more (the contract is terminated or removed, or has no date), so the task is done.
 */
public record ContractTaskEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID contractId,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String triggeredBy,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String description,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime dueDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean closed) {
}
