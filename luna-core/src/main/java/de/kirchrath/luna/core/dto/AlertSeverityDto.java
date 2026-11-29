package de.kirchrath.luna.core.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum AlertSeverityDto {
    INFO,
    WARNING,
    CRITICAL
}
