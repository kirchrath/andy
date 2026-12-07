package de.kirchrath.andy.task.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import de.kirchrath.andy.task.api.TaskPriorityDto;
import de.kirchrath.andy.task.api.TaskStatusDto;
import io.swagger.v3.oas.annotations.media.Schema;

public record TaskListItemDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime dueDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TaskPriorityDto priority,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TaskStatusDto status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean edited,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID projectId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<String> tags) {
}
