package de.kirchrath.andy.kafka.dto;

import java.time.OffsetDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

public record KafkaAlertDataDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String cluster,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LifeAreaDto area,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String topic,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String originalTopic,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int partition,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long offset,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) OffsetDateTime timestamp,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String key,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String value,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean valueTruncated,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String exceptionClass,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String exceptionMessage) {
}
