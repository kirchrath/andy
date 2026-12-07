package de.kirchrath.andy.analysis.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;


class AiTestClientTest {

    private final ChatModel chatModel = mock(ChatModel.class);
    private final ChatClient client = client();
    private final AiTestClient aiTestClient = new AiTestClient();

    private ChatClient client() {
        when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        return ChatClient.builder(chatModel).build();
    }

    @Test
    void thatTheAnswerOfTheProviderShouldBeReturned() {
        // given
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage("OK")))));

        // when / then
        assertThat(aiTestClient.ask(client, "Say OK", Duration.ofSeconds(5))).isEqualTo("OK");
    }

    @Test
    void thatNoContentShouldResultIntoAnEmptyAnswer() {
        // given
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage((String) null)))));

        // when / then
        assertThat(aiTestClient.ask(client, "Say OK", Duration.ofSeconds(5))).isEmpty();
    }

    @Test
    void thatAFailingProviderShouldResultIntoItsReason() {
        // given
        when(chatModel.call(any(Prompt.class))).thenThrow(new IllegalStateException("connection refused"));

        // when / then
        assertThatThrownBy(() -> aiTestClient.ask(client, "Say OK", Duration.ofSeconds(5)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("connection refused");
    }

    @Test
    void thatAProviderThatDoesNotAnswerShouldResultIntoATimeout() {
        // given
        var never = new CountDownLatch(1);
        when(chatModel.call(any(Prompt.class))).thenAnswer(invocation -> {
            never.await();
            return null;
        });

        // when / then
        assertThatThrownBy(() -> aiTestClient.ask(client, "Say OK", Duration.ofMillis(200)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No answer within");
        never.countDown();
    }

    @Test
    void thatAnInterruptedTestShouldKeepTheInterruption() {
        // given
        var never = new CountDownLatch(1);
        when(chatModel.call(any(Prompt.class))).thenAnswer(invocation -> {
            never.await();
            return null;
        });
        Thread.currentThread().interrupt();

        // when / then
        assertThatThrownBy(() -> aiTestClient.ask(client, "Say OK", Duration.ofSeconds(5)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The test was interrupted");
        assertThat(Thread.interrupted()).isTrue();
        never.countDown();
    }
}
