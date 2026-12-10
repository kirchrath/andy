package de.kirchrath.andy.analysis.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum ElementTypeDto {
    TASK,
    APPOINTMENT,
    NOTE,
    SHOPPING,
    CONTRACT,
    INVOICE
}
