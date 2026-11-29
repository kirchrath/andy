package de.kirchrath.andy.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record ProjectDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ProjectDataDto data,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit) {
}
