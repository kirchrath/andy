package de.kirchrath.andy.core.outbound;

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

import de.kirchrath.andy.core.config.AiProperties;
import de.kirchrath.andy.core.config.AiProviders;
import de.kirchrath.andy.core.config.ChatModelFactory;
import de.kirchrath.andy.core.config.ChatModelTestConfig;
import de.kirchrath.andy.core.data.entity.LifeArea;

class AreaChatClientsTest {

    @Test
    void thatFixedClientsShouldBeReturnedByArea() {
        // given
        var client = ChatClient.builder(chatModel()).build();

        // when
        var clients = new AreaChatClients(Map.of(LifeArea.WORK, client));

        // then
        assertThat(clients.of(LifeArea.WORK)).isSameAs(client);
        assertThat(clients.of(LifeArea.PERSONAL)).isNull();
    }

    @Test
    void thatTheClientOfAProviderShouldBeBuiltOnceAndANewProviderShouldGetANewClient() {
        // given
        var first = new AiProperties.Provider(AiProperties.Type.OLLAMA, null, "llama3", null);
        var second = new AiProperties.Provider(AiProperties.Type.OLLAMA, null, "mistral", null);
        var current = new java.util.concurrent.atomic.AtomicReference<>(first);
        AiProviders providers = area -> current.get();
        var factory = mock(ChatModelFactory.class);
        when(factory.create(any())).thenAnswer(invocation -> chatModel());
        var clients = new AreaChatClients(providers, factory);

        // when
        var before = clients.of(LifeArea.WORK);
        var again = clients.of(LifeArea.PERSONAL);
        current.set(second);
        var after = clients.of(LifeArea.WORK);

        // then
        assertThat(again).isSameAs(before);
        assertThat(after).isNotSameAs(before);
        verify(factory, times(2)).create(any());
    }

    private static ChatModel chatModel() {
        var chatModel = mock(ChatModel.class);
        ChatModelTestConfig.stubOptions(chatModel);
        return chatModel;
    }
}
