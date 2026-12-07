package de.kirchrath.andy.analysis.outbound;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.config.AnalysisProperties;
import de.kirchrath.andy.analysis.data.entity.AiProviderType;
import de.kirchrath.andy.analysis.dto.AnalysisRequestDto;
import de.kirchrath.andy.analysis.dto.ExtractedTaskDto;

/** Asks the AI provider of the tenant for the tasks in an input, but not for longer than the timeout. */
@Component
public class TaskExtractor {

    private static final ParameterizedTypeReference<List<ExtractedTaskDto>> RESULT_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final ChatModelFactory chatModelFactory;
    private final AnalysisProperties properties;

    public TaskExtractor(ChatModelFactory chatModelFactory, AnalysisProperties properties) {
        this.chatModelFactory = chatModelFactory;
        this.properties = properties;
    }

    /**
     * @param referenceTime the point in time relative dates of the input refer to
     * @return the valid tasks of the answer; none if the input holds none
     * @throws IllegalStateException if the provider fails, does not answer in time or answers nonsense
     */
    public List<ExtractedTaskDto> extract(AnalysisRequestDto request, OffsetDateTime referenceTime) {
        var model = chatModelFactory.create(AiProviderType.valueOf(request.type().name()), request.baseUrl(),
                request.model(), request.apiKey());
        var answer = CompletableFuture.supplyAsync(() -> ChatClient.create(model).prompt()
                .user(user -> user.text(properties.taskPrompt())
                        .param("text", request.text())
                        .param("referenceTime", referenceTime.toString()))
                .call()
                .entity(RESULT_TYPE));
        try {
            var tasks = answer.get(properties.timeout().toMillis(), TimeUnit.MILLISECONDS);
            return tasks == null ? List.of() : tasks.stream().filter(TaskExtractor::isValid).toList();
        } catch (TimeoutException exception) {
            answer.cancel(true);
            throw new IllegalStateException("No answer within " + properties.timeout().toSeconds() + " seconds", exception);
        } catch (ExecutionException exception) {
            throw new IllegalStateException(String.valueOf(exception.getCause().getMessage()), exception.getCause());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("The analysis was interrupted", exception);
        }
    }

    private static boolean isValid(ExtractedTaskDto task) {
        return task != null && task.title() != null && !task.title().isBlank() && task.priority() != null;
    }
}
