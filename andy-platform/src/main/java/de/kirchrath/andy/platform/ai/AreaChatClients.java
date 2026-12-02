package de.kirchrath.andy.platform.ai;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import org.springframework.ai.chat.client.ChatClient;

/**
 * The chat client of each life area, so that every input is handled by the provider of its area. With {@link AiProviders} the
 * provider is asked on every call, so that a change of the settings takes effect at once; the client of a provider is built once.
 */
public class AreaChatClients {

    private final Function<String, ChatClient> source;

    public AreaChatClients(Map<String, ChatClient> clients) {
        var copy = Map.copyOf(clients);
        this.source = copy::get;
    }

    public AreaChatClients(AiProviders aiProviders, ChatModelFactory chatModelFactory) {
        var built = new ConcurrentHashMap<AiProvider, ChatClient>();
        this.source = area -> built.computeIfAbsent(
                aiProviders.providerFor(area), provider -> ChatClient.builder(chatModelFactory.create(provider)).build());
    }

    /** @param area the name of the life area */
    public ChatClient of(String area) {
        return source.apply(area);
    }
}
