package de.kirchrath.andy.analysis.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record ElementTypeUpdateDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean active) {
}
