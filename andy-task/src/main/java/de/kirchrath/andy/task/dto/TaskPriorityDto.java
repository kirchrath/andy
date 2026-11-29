package de.kirchrath.andy.task.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum TaskPriorityDto {
    LOW,
    NORMAL,
    HIGH
}
