package de.kirchrath.andy.platform.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;


class AreaChatClientsTest {

    @Test
    void thatFixedClientsShouldBeReturnedByArea() {
        // given
        var client = ChatClient.builder(chatModel()).build();

        // when
        var clients = new AreaChatClients(Map.of("WORK", client));

        // then
        assertThat(clients.of("WORK")).isSameAs(client);
        assertThat(clients.of("PERSONAL")).isNull();
    }

    @Test
    void thatTheClientOfAProviderShouldBeBuiltOnceAndANewProviderShouldGetANewClient() {
        // given
        var first = new AiProvider(AiProvider.Type.OLLAMA, null, "llama3", null);
        var second = new AiProvider(AiProvider.Type.OLLAMA, null, "mistral", null);
        var current = new java.util.concurrent.atomic.AtomicReference<>(first);
        AiProviders providers = area -> current.get();
        var factory = mock(ChatModelFactory.class);
        when(factory.create(any())).thenAnswer(invocation -> chatModel());
        var clients = new AreaChatClients(providers, factory);

        // when
        var before = clients.of("WORK");
        var again = clients.of("PERSONAL");
        current.set(second);
        var after = clients.of("WORK");

        // then
        assertThat(again).isSameAs(before);
        assertThat(after).isNotSameAs(before);
        verify(factory, times(2)).create(any());
    }

    private static ChatModel chatModel() {
        var chatModel = mock(ChatModel.class);
        return chatModel;
    }
}
