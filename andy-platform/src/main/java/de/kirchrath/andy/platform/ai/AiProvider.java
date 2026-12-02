package de.kirchrath.andy.platform.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * An AI provider.
 *
 * @param type    the API of the provider
 * @param baseUrl the address of the API; the default address of the type if empty
 * @param model   the chat model
 * @param apiKey  the API key; not needed for Ollama
 */
public record AiProvider(@NotNull Type type, String baseUrl, @NotBlank String model, String apiKey) {

    public AiProvider {
        // The stack passes an unset base URL as empty variable.
        baseUrl = baseUrl == null || baseUrl.isBlank() ? null : baseUrl;
    }

    public enum Type {
        OLLAMA,
        ANTHROPIC,
        OPENAI
    }
}
