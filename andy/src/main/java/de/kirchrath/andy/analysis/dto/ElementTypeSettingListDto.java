package de.kirchrath.andy.analysis.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

public record ElementTypeSettingListDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<ElementTypeSettingDto> items) {
}
