package de.kirchrath.andy.graph.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

public record GraphEdgeDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID source,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID target,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) EdgeKindDto kind) {
}
