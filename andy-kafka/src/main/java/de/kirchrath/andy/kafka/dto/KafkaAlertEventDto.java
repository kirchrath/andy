package de.kirchrath.andy.kafka.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** One message of a foreign dead letter topic; the id is fixed by cluster, topic, partition and offset. */
public record KafkaAlertEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) KafkaAlertDataDto data) {
}
