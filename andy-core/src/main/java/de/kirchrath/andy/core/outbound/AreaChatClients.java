package de.kirchrath.andy.core.outbound;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import org.springframework.ai.chat.client.ChatClient;

import de.kirchrath.andy.core.config.AiProperties;
import de.kirchrath.andy.core.config.AiProviders;
import de.kirchrath.andy.core.config.ChatModelFactory;
import de.kirchrath.andy.core.data.entity.LifeArea;

/**
 * The chat client of each life area, so that every input is analyzed by the provider of its area. With {@link AiProviders} the
 * provider is asked on every call, so that a change of the settings takes effect at once; the client of a provider is built once.
 */
public class AreaChatClients {

    private final Function<LifeArea, ChatClient> source;

    public AreaChatClients(Map<LifeArea, ChatClient> clients) {
        var copy = Map.copyOf(clients);
        this.source = copy::get;
    }

    public AreaChatClients(AiProviders aiProviders, ChatModelFactory chatModelFactory) {
        var built = new ConcurrentHashMap<AiProperties.Provider, ChatClient>();
        this.source = area -> built.computeIfAbsent(
                aiProviders.providerFor(area), provider -> ChatClient.builder(chatModelFactory.create(provider)).build());
    }

    public ChatClient of(LifeArea area) {
        return source.apply(area);
    }
}
