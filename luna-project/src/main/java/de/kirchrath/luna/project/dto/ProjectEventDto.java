package de.kirchrath.luna.project.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** Full state of a project, published on Kafka after every change. */
public record ProjectEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ProjectDataDto data) {
}
