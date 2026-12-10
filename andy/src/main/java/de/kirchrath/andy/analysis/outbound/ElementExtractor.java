package de.kirchrath.andy.analysis.outbound;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Predicate;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.config.AnalysisProperties;
import de.kirchrath.andy.analysis.data.entity.AiProviderType;
import de.kirchrath.andy.analysis.dto.AnalysisRequestDto;
import de.kirchrath.andy.analysis.dto.ExtractedAppointmentDto;
import de.kirchrath.andy.analysis.dto.ExtractedNoteDto;
import de.kirchrath.andy.analysis.dto.ExtractedContractDto;
import de.kirchrath.andy.analysis.dto.ExtractedInvoiceDto;
import de.kirchrath.andy.analysis.dto.ExtractedShoppingDto;
import de.kirchrath.andy.analysis.dto.ExtractedTaskDto;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import de.kirchrath.andy.analysis.dto.ProjectDecisionDto;

/** Asks the AI provider of the tenant, once per element type, for the elements in an input, but not for longer than the timeout. */
@Component
public class ElementExtractor {

    private static final ParameterizedTypeReference<List<ExtractedTaskDto>> TASKS =
            new ParameterizedTypeReference<>() {
            };
    private static final ParameterizedTypeReference<List<ExtractedAppointmentDto>> APPOINTMENTS =
            new ParameterizedTypeReference<>() {
            };

    private static final ParameterizedTypeReference<List<ExtractedNoteDto>> NOTES =
            new ParameterizedTypeReference<>() {
            };

    private static final ParameterizedTypeReference<List<ExtractedShoppingDto>> SHOPPING =
            new ParameterizedTypeReference<>() {
            };

    private static final ParameterizedTypeReference<List<ExtractedContractDto>> CONTRACT =
            new ParameterizedTypeReference<>() {
            };

    private static final ParameterizedTypeReference<List<ExtractedInvoiceDto>> INVOICE =
            new ParameterizedTypeReference<>() {
            };

    private final ChatModelFactory chatModelFactory;
    private final AnalysisProperties properties;

    public ElementExtractor(ChatModelFactory chatModelFactory, AnalysisProperties properties) {
        this.chatModelFactory = chatModelFactory;
        this.properties = properties;
    }

    /**
     * @param referenceTime the point in time relative dates of the input refer to
     * @return the valid tasks of the answer; none if the input holds none
     * @throws IllegalStateException if the provider fails, does not answer in time or answers nonsense
     */
    public List<ExtractedTaskDto> extractTasks(AnalysisRequestDto request, OffsetDateTime referenceTime) {
        return extract(request, referenceTime, properties.taskPrompt(), TASKS,
                task -> task != null && hasText(task.title()) && task.priority() != null);
    }

    /** As {@link #extractTasks}, for appointments. */
    public List<ExtractedAppointmentDto> extractAppointments(AnalysisRequestDto request, OffsetDateTime referenceTime) {
        return extract(request, referenceTime, properties.appointmentPrompt(), APPOINTMENTS,
                appointment -> appointment != null && hasText(appointment.title()) && appointment.start() != null);
    }

    /** As {@link #extractTasks}, for notes. */
    public List<ExtractedNoteDto> extractNotes(AnalysisRequestDto request, OffsetDateTime referenceTime) {
        return extract(request, referenceTime, properties.notePrompt(), NOTES,
                note -> note != null && hasText(note.title()) && hasText(note.summary()));
    }

    /** As {@link #extractTasks}, for the shopping list. */
    public List<ExtractedShoppingDto> extractShopping(AnalysisRequestDto request, OffsetDateTime referenceTime) {
        return extract(request, referenceTime, properties.shoppingPrompt(), SHOPPING,
                item -> item != null && hasText(item.text()) && item.action() != null);
    }

    /** As {@link #extractTasks}, for contracts. */
    public List<ExtractedContractDto> extractContracts(AnalysisRequestDto request, OffsetDateTime referenceTime) {
        return extract(request, referenceTime, properties.contractPrompt(), CONTRACT,
                contract -> contract != null && hasText(contract.title()));
    }

    /** As {@link #extractTasks}, for invoices. */
    public List<ExtractedInvoiceDto> extractInvoices(AnalysisRequestDto request, OffsetDateTime referenceTime) {
        return extract(request, referenceTime, properties.invoicePrompt(), INVOICE,
                invoice -> invoice != null && hasText(invoice.sender()));
    }

    /**
     * Asks the AI for the project of the input among {@code request.projects()}.
     *
     * @return the decision; {@code null} if the AI answers nothing
     * @throws IllegalStateException as {@link #extractTasks}
     */
    public ProjectDecisionDto decideProject(AnalysisRequestDto request) {
        var projects = request.projects().isEmpty() ? "(none yet)" : request.projects().stream()
                .map(project -> "- " + project.id() + ": " + project.name()
                        + (project.description() == null ? "" : " - " + project.description()))
                .collect(Collectors.joining("\n"));
        return call(request, properties.projectPrompt(), Map.of("projects", projects, "text", request.text()),
                spec -> spec.entity(ProjectDecisionDto.class));
    }

    private <T> List<T> extract(AnalysisRequestDto request, OffsetDateTime referenceTime, Resource prompt,
            ParameterizedTypeReference<List<T>> resultType, Predicate<T> valid) {
        var elements = call(request, prompt, Map.of("text", request.text(), "referenceTime", referenceTime.toString(),
                "knownTags", request.knownTags().isEmpty() ? "(none yet)" : String.join(", ", request.knownTags())),
                spec -> spec.entity(resultType));
        return elements == null ? List.of() : elements.stream().filter(valid).toList();
    }

    private <T> T call(AnalysisRequestDto request, Resource prompt, Map<String, Object> parameters,
            Function<ChatClient.CallResponseSpec, T> read) {
        var model = chatModelFactory.create(AiProviderType.valueOf(request.type().name()), request.baseUrl(),
                request.model(), request.apiKey());
        var answer = CompletableFuture.supplyAsync(() -> read.apply(ChatClient.create(model).prompt()
                .user(user -> user.text(prompt).params(parameters))
                .call()));
        try {
            return answer.get(properties.timeout().toMillis(), TimeUnit.MILLISECONDS);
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

    private static boolean hasText(String text) {
        return text != null && !text.isBlank();
    }
}
