package de.kirchrath.andy.target.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum TargetKindDto {
    APPOINTMENT,
    TASK,
    NOTE,
    SHOPPING
}
