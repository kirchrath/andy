package de.kirchrath.luna.alert.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum AlertSeverityDto {
    INFO, WARNING, CRITICAL
}
