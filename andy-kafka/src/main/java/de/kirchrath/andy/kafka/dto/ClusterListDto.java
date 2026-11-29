package de.kirchrath.andy.kafka.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

public record ClusterListDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<ClusterDto> items) {
}
