package de.kirchrath.andy.kafka.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record ClusterEnabledDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled) {
}
