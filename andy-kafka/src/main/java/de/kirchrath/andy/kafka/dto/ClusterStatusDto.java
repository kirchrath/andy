package de.kirchrath.andy.kafka.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum ClusterStatusDto {
    OK,
    FAILED
}
