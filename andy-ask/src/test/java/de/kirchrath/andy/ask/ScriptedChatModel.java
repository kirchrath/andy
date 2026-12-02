package de.kirchrath.andy.ask;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.function.Function;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;

import reactor.core.publisher.Flux;

/** A chat model that answers as the test says: each call takes the next scripted answer (text pieces or tool calls). */
public class ScriptedChatModel implements ChatModel {

    public final List<Prompt> prompts = new ArrayList<>();
    private final Queue<Function<Prompt, Flux<ChatResponse>>> script = new LinkedList<>();

    public ScriptedChatModel then(Function<Prompt, Flux<ChatResponse>> answer) {
        script.add(answer);
        return this;
    }

    public ScriptedChatModel thenText(String... pieces) {
        return then(prompt -> Flux.fromArray(pieces).map(ScriptedChatModel::text));
    }

    public ScriptedChatModel thenToolCall(String name, String arguments) {
        return then(prompt -> Flux.just(toolCall(name, arguments)));
    }

    public ScriptedChatModel thenFail(RuntimeException exception) {
        return then(prompt -> Flux.error(exception));
    }

    public static ChatResponse text(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }

    public static ChatResponse toolCall(String name, String arguments) {
        var call = new AssistantMessage.ToolCall("call-" + name, "function", name, arguments);
        return new ChatResponse(List.of(new Generation(AssistantMessage.builder().toolCalls(List.of(call)).build(),
                org.springframework.ai.chat.metadata.ChatGenerationMetadata.builder().finishReason("tool_calls").build())));
    }

    /** What the tools answered in the last prompt. */
    public static List<String> toolResults(Prompt prompt) {
        return prompt.getInstructions().stream()
                .filter(ToolResponseMessage.class::isInstance)
                .flatMap(message -> ((ToolResponseMessage) message).getResponses().stream())
                .map(ToolResponseMessage.ToolResponse::responseData)
                .toList();
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        return stream(prompt).blockLast();
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        prompts.add(prompt);
        return script.remove().apply(prompt);
    }

    @Override
    public ChatOptions getOptions() {
        return ToolCallingChatOptions.builder().build();
    }
}
