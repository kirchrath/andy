package de.kirchrath.andy.analysis.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.openai.OpenAiChatModel;

import de.kirchrath.andy.analysis.data.entity.AiProviderType;

class ChatModelFactoryTest {

    private final ChatModelFactory chatModelFactory = new ChatModelFactory();

    @Test
    void thatAnOllamaProviderShouldResultIntoAnOllamaModelWithItsModelName() {
        // given / when
        var model = chatModelFactory.create(AiProviderType.OLLAMA, "http://ollama:11434", "llama3", null);

        // then
        assertThat(model).isInstanceOf(OllamaChatModel.class);
        assertThat(model.getOptions().getModel()).isEqualTo("llama3");
    }

    @Test
    void thatAnOllamaProviderWithoutBaseUrlShouldResultIntoAnOllamaModel() {
        // given / when
        var model = chatModelFactory.create(AiProviderType.OLLAMA, null, "llama3", null);

        // then
        assertThat(model).isInstanceOf(OllamaChatModel.class);
    }

    @Test
    void thatAnAnthropicProviderShouldResultIntoAnAnthropicModelWithItsModelName() {
        // given / when
        var model = chatModelFactory.create(AiProviderType.ANTHROPIC, null, "claude-test", "key");

        // then
        assertThat(model).isInstanceOf(AnthropicChatModel.class);
        assertThat(model.getOptions().getModel()).isEqualTo("claude-test");
    }

    @Test
    void thatAnOpenAiProviderShouldResultIntoAnOpenAiModelWithItsModelName() {
        // given / when
        var model = chatModelFactory.create(AiProviderType.OPENAI, "https://ai.example.org", "stub", "key");

        // then
        assertThat(model).isInstanceOf(OpenAiChatModel.class);
        assertThat(model.getOptions().getModel()).isEqualTo("stub");
    }
}
