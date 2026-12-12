package de.kirchrath.andy.analysis.dto;

import de.kirchrath.andy.platform.api.AuditDto;
import io.swagger.v3.oas.annotations.media.Schema;

/** The AI provider of the tenant; the API key is never shown, only whether one is set. */
public record AiSettingDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AiProviderTypeDto type,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String baseUrl,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String model,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean apiKeySet,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean ollamaAllowed,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int askMaxToolCalls,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int askMaxResults,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit) {
}
