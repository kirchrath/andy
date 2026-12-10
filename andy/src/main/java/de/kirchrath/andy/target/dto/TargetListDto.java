package de.kirchrath.andy.target.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

public record TargetListDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<TargetDto> items) {
}
