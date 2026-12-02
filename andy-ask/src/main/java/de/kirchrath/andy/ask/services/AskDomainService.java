package de.kirchrath.andy.ask.services;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.springframework.ai.chat.client.advisor.ToolCallAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.model.tool.ToolCallLimitBehavior;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import de.kirchrath.andy.ask.config.AskProperties;
import de.kirchrath.andy.ask.dto.AskEventDto;
import de.kirchrath.andy.ask.dto.AskToolSet;
import de.kirchrath.andy.ask.dto.AskMessageDto;
import de.kirchrath.andy.ask.dto.AskRoleDto;
import de.kirchrath.andy.ask.dto.LifeAreaDto;
import de.kirchrath.andy.platform.ai.AiProviders;
import de.kirchrath.andy.platform.ai.AreaChatClients;
import lombok.extern.slf4j.Slf4j;

/**
 * Answers a question with the provider of its life area. The model gets the tools of the question and calls them as often as it
 * wants within its budget (see {@link AskToolSet}); as a backstop the tool calling manager stops the question after a few calls
 * more. The answer is passed on piece by piece while the model writes it.
 */
@Slf4j
@Service
// The model is waited for, so no transaction (and no connection) is held; the tools read in short transactions of their own.
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class AskDomainService {

    static final String NOT_CONFIGURED = "NOT_CONFIGURED";
    static final String NO_TOOL_SUPPORT = "NO_TOOL_SUPPORT";
    static final String NO_ANSWER = "NO_ANSWER";
    static final String FAILED = "FAILED";
    /** The tools refuse calls over the budget; the manager only stops a model that goes on asking for them. */
    static final int BACKSTOP = 4;
    private static final int MAX_ERROR_LENGTH = 300;

    private final AreaChatClients areaChatClients;
    private final AiProviders aiProviders;
    private final AskProperties askProperties;
    private final AskPromptFactory promptFactory;

    public AskDomainService(
            AreaChatClients areaChatClients,
            AiProviders aiProviders,
            AskProperties askProperties,
            AskPromptFactory promptFactory) {
        this.areaChatClients = areaChatClients;
        this.aiProviders = aiProviders;
        this.askProperties = askProperties;
        this.promptFactory = promptFactory;
    }

    public boolean isConfigured(LifeAreaDto area) {
        return aiProviders.isConfigured(area.name());
    }

    /** @throws IllegalArgumentException if the last message is not a question of the user */
    public void ask(LifeAreaDto area, List<AskMessageDto> messages, AskToolSet tools, Consumer<AskEventDto> sink) {
        if (messages.isEmpty() || messages.getLast().role() != AskRoleDto.USER) {
            throw new IllegalArgumentException("The last message must be a question of the user");
        }
        if (!isConfigured(area)) {
            sink.accept(new AskEventDto.Error(NOT_CONFIGURED, "No AI provider is set up for the life area " + area));
            return;
        }
        var answer = new StringBuilder();
        try {
            stream(area, messages, tools, answer, sink);
            if (answer.isEmpty()) {
                sink.accept(new AskEventDto.Error(NO_ANSWER, "The model gave no answer"));
                return;
            }
            var sources = tools.sources(answer.toString());
            if (!sources.isEmpty()) {
                sink.accept(new AskEventDto.Sources(sources));
            }
            sink.accept(new AskEventDto.Done(tools.limited()));
        } catch (RuntimeException exception) {
            log.warn("Could not answer a question of life area {}", area, exception);
            sink.accept(error(exception));
        }
    }

    private void stream(
            LifeAreaDto area, List<AskMessageDto> messages, AskToolSet tools, StringBuilder answer, Consumer<AskEventDto> sink) {
        var advisor = ToolCallAdvisor.builder()
                .toolCallingManager(ToolCallingManager.builder()
                        .maxTotalToolCalls(askProperties.maxToolCalls() + BACKSTOP)
                        .onLimitExceeded(ToolCallLimitBehavior.THROW)
                        .build())
                .build();
        var chunks = areaChatClients.of(area.name()).mutate().defaultAdvisors(advisor).build()
                .prompt()
                .messages(history(area, messages))
                .toolCallbacks(tools.callbacks())
                .stream()
                .chatResponse()
                .toIterable();
        for (var chunk : chunks) {
            chunk.getResults().stream()
                    .map(generation -> generation.getOutput().getText())
                    .filter(StringUtils::hasLength)
                    .forEach(text -> {
                        answer.append(text);
                        sink.accept(new AskEventDto.Text(text));
                    });
        }
    }

    private List<Message> history(LifeAreaDto area, List<AskMessageDto> messages) {
        var start = Math.max(0, messages.size() - askProperties.maxHistory());
        var history = new ArrayList<Message>();
        history.add(new SystemMessage(promptFactory.systemPrompt(area)));
        for (var message : messages.subList(start, messages.size())) {
            history.add(message.role() == AskRoleDto.USER
                    ? new UserMessage(message.content())
                    : new AssistantMessage(message.content()));
        }
        return history;
    }

    private static AskEventDto error(RuntimeException exception) {
        var message = String.valueOf(exception.getMessage());
        var code = message.toLowerCase().contains("does not support tools") ? NO_TOOL_SUPPORT : FAILED;
        return new AskEventDto.Error(code, message.length() > MAX_ERROR_LENGTH ? message.substring(0, MAX_ERROR_LENGTH) : message);
    }
}
