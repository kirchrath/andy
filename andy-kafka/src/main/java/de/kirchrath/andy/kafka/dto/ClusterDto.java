package de.kirchrath.andy.kafka.dto;

import java.time.OffsetDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

/** A configured cluster and how reading it goes; the credentials are never part of it. */
public record ClusterDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LifeAreaDto area,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String bootstrapServers,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String topicPattern,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ClusterStatusDto status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int failures,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String lastError,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime lastPolledDate) {
}
