package de.kirchrath.andy.ask.inbound;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.api.TenantChatModel;
import de.kirchrath.andy.ask.config.AskProperties;
import de.kirchrath.andy.ask.services.AskApplicationService;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TimeProvider;
import reactor.core.publisher.Flux;

/** Asks the AI provider of the tenant a question and lets it look things up with {@link AskTools}; the answer comes in parts. */
@Component
public class AskAssistant {

    private final AskProperties properties;
    private final TenantContext context;
    private final AskApplicationService service;
    private final TimeProvider timeProvider;

    public AskAssistant(AskProperties properties, TenantContext context, AskApplicationService service, TimeProvider timeProvider) {
        this.properties = properties;
        this.context = context;
        this.service = service;
        this.timeProvider = timeProvider;
    }

    /**
     * @param tokens  the answer, part by part; it fails if the provider fails or does not answer in time
     * @param sources the ids of the items the answer rests on; complete when {@code tokens} has ended
     */
    public record Answer(Flux<String> tokens, java.util.function.Supplier<List<UUID>> sources) {
    }

    public Answer ask(TenantChatModel chat, UUID tenantId, List<AskTurn> history, String question, Locale language) {
        var tools = new AskTools(tenantId, context, service, properties.timeZone(), chat.maxToolCalls(), chat.maxResults());
        var messages = history.stream()
                .skip(Math.max(0, history.size() - properties.historySize()))
                .<Message>map(turn -> turn.fromMember() ? new UserMessage(turn.text()) : new AssistantMessage(turn.text()))
                .toList();
        var tokens = ChatClient.create(chat.model()).prompt()
                .system(system -> system.text(prompt())
                        .param("today", LocalDate.ofInstant(timeProvider.now().toInstant(), properties.timeZone()).toString())
                        .param("zone", properties.timeZone().getId())
                        .param("language", language.getDisplayLanguage(Locale.ENGLISH)))
                .messages(messages)
                .user(question)
                .tools(tools)
                .stream()
                .content()
                .timeout(properties.timeout());
        return new Answer(tokens, tools::sources);
    }

    private String prompt() {
        try {
            return properties.prompt().getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
