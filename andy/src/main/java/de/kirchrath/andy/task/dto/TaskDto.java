package de.kirchrath.andy.task.dto;

import de.kirchrath.andy.platform.api.AuditDto;
import de.kirchrath.andy.task.api.TaskDataDto;
import io.swagger.v3.oas.annotations.media.Schema;

public record TaskDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TaskDataDto data,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit) {
}
