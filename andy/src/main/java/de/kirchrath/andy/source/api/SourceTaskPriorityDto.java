package de.kirchrath.andy.source.api;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum SourceTaskPriorityDto {
    LOW,
    NORMAL,
    HIGH
}
