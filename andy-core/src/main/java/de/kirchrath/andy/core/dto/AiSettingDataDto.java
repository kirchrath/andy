package de.kirchrath.andy.core.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * @param type    the API of the provider
 * @param baseUrl the address of the API; the default address of the type if empty (Ollama: {@code http://localhost:11434})
 * @param model   the chat model
 */
public record AiSettingDataDto(
        @NotNull @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AiProviderTypeDto type,
        String baseUrl,
        @NotBlank @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String model) {
}
