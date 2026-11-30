package de.kirchrath.andy.graph.dto;

import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A node: for tasks, notes, appointments, alerts and projects the id is the id of the element or project (so the
 * details are at {@code /<kind>/<id>}); tags carry the tag and days the date in {@code label}.
 */
public record GraphNodeDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) NodeKindDto kind,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LifeAreaDto area,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String label,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean active,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate date) {
}
