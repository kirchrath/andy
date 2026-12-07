package de.kirchrath.andy.analysis.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * @param type    the API of the provider
 * @param baseUrl the address of the API; the default address of the type if empty
 * @param model   the chat model
 * @param apiKey  a new API key; without one the key set before stays
 */
public record AiSettingUpdateDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull AiProviderTypeDto type,
        @Size(max = 2000) String baseUrl,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 200) String model,
        @Size(max = 1000) String apiKey) {
}
