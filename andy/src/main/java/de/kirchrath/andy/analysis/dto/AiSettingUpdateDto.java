package de.kirchrath.andy.analysis.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * @param type    the API of the provider
 * @param baseUrl the address of the API; the default address of the type if empty
 * @param model   the chat model
 * @param apiKey  a new API key; without one the key set before stays
 * @param askMaxToolCalls how many tool calls the AI may make for one question (1 to 20); without a value the one set before stays
 * @param askMaxResults   how many hits one search of a question returns (1 to 100); without a value the one set before stays
 */
public record AiSettingUpdateDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull AiProviderTypeDto type,
        @Size(max = 2000) String baseUrl,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 200) String model,
        @Size(max = 1000) String apiKey,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Min(1) @Max(20) Integer askMaxToolCalls,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Min(1) @Max(100) Integer askMaxResults) {
}
