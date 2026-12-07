package de.kirchrath.andy.analysis.outbound;

import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.data.entity.AiProviderType;

/** Builds the chat model of the provider of a tenant; every tenant has its own. */
@Component
public class ChatModelFactory {

    /**
     * @param baseUrl the address of the API; the default address of the type if {@code null}
     * @param apiKey  the decrypted API key; not needed for Ollama
     */
    public ChatModel create(AiProviderType type, String baseUrl, String model, String apiKey) {
        return switch (type) {
            case OLLAMA -> {
                var api = OllamaApi.builder();
                if (baseUrl != null) {
                    api.baseUrl(baseUrl);
                }
                yield OllamaChatModel.builder()
                        .ollamaApi(api.build())
                        .options(OllamaChatOptions.builder().model(model).build())
                        .build();
            }
            case ANTHROPIC -> AnthropicChatModel.builder()
                    .options(AnthropicChatOptions.builder().baseUrl(baseUrl).apiKey(apiKey).model(model).build())
                    .build();
            case OPENAI -> OpenAiChatModel.builder()
                    .options(OpenAiChatOptions.builder().baseUrl(baseUrl).apiKey(apiKey).model(model).build())
                    .build();
        };
    }
}
