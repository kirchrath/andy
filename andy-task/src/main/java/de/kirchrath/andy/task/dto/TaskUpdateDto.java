package de.kirchrath.andy.task.dto;

import java.time.OffsetDateTime;
import java.util.List;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * New data of a task; {@code version} is the version the client read (optimistic locking). A missing
 * {@code projectId} removes the project of the task, missing {@code tags} remove its tags (they are normalized).
 */
public record TaskUpdateDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 500) String title,
        @Size(max = 10_000) String description,
        OffsetDateTime dueDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull TaskPriorityDto priority,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID projectId,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 100) List<String> tags,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long version) {
}
