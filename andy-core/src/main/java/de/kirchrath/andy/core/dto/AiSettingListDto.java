package de.kirchrath.andy.core.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/** The AI settings of all life areas. */
public record AiSettingListDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AiSettingListItemDto> items) {
}
