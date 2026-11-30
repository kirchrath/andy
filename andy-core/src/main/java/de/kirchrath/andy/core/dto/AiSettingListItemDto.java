package de.kirchrath.andy.core.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * @param area      the life area
 * @param data      the chosen provider; {@code null} as long as the area has none (no analysis then)
 * @param apiKeySet whether an API key was handed over since the start (it is kept by the shell, not shown)
 */
public record AiSettingListItemDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LifeAreaDto area,
        AiSettingDataDto data,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean apiKeySet) {
}
