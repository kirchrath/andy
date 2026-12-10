package de.kirchrath.andy.source.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

public record SourceListDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<SourceDto> items) {
}
