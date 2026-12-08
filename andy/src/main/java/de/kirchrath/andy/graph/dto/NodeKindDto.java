package de.kirchrath.andy.graph.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum NodeKindDto {
    TASK,
    NOTE,
    APPOINTMENT,
    CONTRACT,
    INVOICE,
    PROJECT,
    TAG,
    DAY
}
