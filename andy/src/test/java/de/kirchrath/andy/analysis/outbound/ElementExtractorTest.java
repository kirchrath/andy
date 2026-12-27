package de.kirchrath.andy.analysis.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.core.io.ByteArrayResource;

import de.kirchrath.andy.analysis.api.AnalysisShoppingActionDto;
import de.kirchrath.andy.analysis.api.AnalysisTaskPriorityDto;
import de.kirchrath.andy.analysis.config.AnalysisProperties;
import de.kirchrath.andy.analysis.config.AnalysisProperties;
import de.kirchrath.andy.analysis.data.entity.AiProviderType;
import de.kirchrath.andy.analysis.dto.AiProviderTypeDto;
import de.kirchrath.andy.analysis.dto.AnalysisRequestDto;

class ElementExtractorTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-07T10:00:00Z");

    private final ChatModelFactory chatModelFactory = mock(ChatModelFactory.class);
    private final ChatModel chatModel = mock(ChatModel.class);
    private final ElementExtractor extractor = extractor(Duration.ofSeconds(5));
    private final AnalysisRequestDto request =
            new AnalysisRequestDto(UUID.randomUUID(), "Buy milk", AiProviderTypeDto.ANTHROPIC, null, "claude", "key",
                    java.util.Set.of(), java.util.List.of(), null, java.util.List.of(), null, "user");

    private ElementExtractor extractor(Duration timeout) {
        when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        when(chatModelFactory.create(AiProviderType.ANTHROPIC, null, "claude", "key")).thenReturn(chatModel);
        var prompt = new ByteArrayResource("Elements at {referenceTime} in: {text}; known: {knownTags}".getBytes());
        var properties = new AnalysisProperties(Duration.ofSeconds(5), 2, Duration.ofMinutes(10), 5, Duration.ofMinutes(1),
                Duration.ofMinutes(60), Duration.ofMinutes(1), Duration.ofSeconds(5), timeout, prompt, prompt, prompt, prompt, prompt, prompt,
                new ByteArrayResource("Projects: {projects} for: {text}".getBytes()), false);
        return new ElementExtractor(chatModelFactory, properties);
    }

    @Test
    void thatTheAnswerShouldResultIntoItsValidTasksOnly() {
        // given
        answer("""
                [{"title": "Buy milk", "description": "2 l", "dueDate": "2026-12-08T10:00:00Z", "priority": "HIGH"},
                 {"title": " ", "priority": "LOW"},
                 {"title": "No priority"},
                 {"priority": "LOW"},
                 null]""");

        // when
        var tasks = extractor.extractTasks(request, NOW);

        // then
        assertThat(tasks).singleElement().satisfies(task -> {
            assertThat(task.title()).isEqualTo("Buy milk");
            assertThat(task.description()).isEqualTo("2 l");
            assertThat(task.priority()).isEqualTo(AnalysisTaskPriorityDto.HIGH);
            assertThat(task.dueDate()).isEqualTo("2026-12-08T10:00:00Z");
        });
    }

    @Test
    void thatTheAnswerShouldResultIntoItsValidShoppingInstructionsOnly() {
        // given
        answer("""
                [{"text": "Milch", "quantity": 2, "action": "ADD"},
                 {"text": "Brot", "action": "CHECK"},
                 {"text": " ", "action": "ADD"},
                 {"text": "No action"},
                 null]""");

        // when
        var items = extractor.extractShopping(request, NOW);

        // then
        assertThat(items).extracting(item -> item.text(), item -> item.quantity(), item -> item.action())
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Milch", 2, AnalysisShoppingActionDto.ADD),
                        org.assertj.core.groups.Tuple.tuple("Brot", null, AnalysisShoppingActionDto.CHECK));
    }

    @Test
    void thatTheAnswerShouldResultIntoItsContractsWithATitleOnly() {
        // given
        answer("""
                [{"title": "Internet", "provider": "Telekom", "startDate": "2026-01-01", "durationMonths": 24, "noticeAmount": 3,
                  "noticeUnit": "MONTHS", "costAmount": 29.99, "costCurrency": "EUR", "costInterval": "MONTHLY"},
                 {"title": " "},
                 null]""");

        // when
        var contracts = extractor.extractContracts(request, NOW);

        // then
        assertThat(contracts).singleElement().satisfies(contract -> {
            assertThat(contract.title()).isEqualTo("Internet");
            assertThat(contract.startDate()).isEqualTo(java.time.LocalDate.of(2026, 1, 1));
            assertThat(contract.noticeUnit()).isEqualTo(de.kirchrath.andy.analysis.api.AnalysisNoticeUnitDto.MONTHS);
            assertThat(contract.costAmount()).isEqualByComparingTo("29.99");
            assertThat(contract.costInterval()).isEqualTo(de.kirchrath.andy.analysis.api.AnalysisContractIntervalDto.MONTHLY);
        });
    }

    @Test
    void thatTheAnswerShouldResultIntoItsInvoicesWithASenderOnly() {
        // given
        answer("""
                [{"sender": "Telekom", "invoiceNumber": "R-1", "amount": 59.9, "currency": "EUR", "invoiceDate": "2026-01-01",
                  "dueDate": "2026-01-15"},
                 {"sender": " "},
                 null]""");

        // when
        var invoices = extractor.extractInvoices(request, NOW);

        // then
        assertThat(invoices).singleElement().satisfies(invoice -> {
            assertThat(invoice.sender()).isEqualTo("Telekom");
            assertThat(invoice.amount()).isEqualByComparingTo("59.9");
            assertThat(invoice.dueDate()).isEqualTo(java.time.LocalDate.of(2026, 1, 15));
        });
    }

    @Test
    void thatNoTasksInTheAnswerShouldResultIntoAnEmptyList() {
        // given
        answer("[]");
        var emptyAnswer = extractor.extractTasks(request, NOW);
        answer("null");

        // when / then
        assertThat(emptyAnswer).isEmpty();
        assertThat(extractor.extractTasks(request, NOW)).isEmpty();
    }

    @Test
    void thatAFailingProviderShouldResultIntoItsReason() {
        // given
        when(chatModel.call(any(Prompt.class))).thenThrow(new IllegalStateException("connection refused"));

        // when / then
        assertThatThrownBy(() -> extractor.extractTasks(request, NOW))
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
        var impatient = extractor(Duration.ofMillis(200));

        // when / then
        assertThatThrownBy(() -> impatient.extractTasks(request, NOW))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("No answer within 0 seconds");
        never.countDown();
    }

    @Test
    void thatAnInterruptedAnalysisShouldKeepTheInterruption() {
        // given
        var never = new CountDownLatch(1);
        when(chatModel.call(any(Prompt.class))).thenAnswer(invocation -> {
            never.await();
            return null;
        });
        Thread.currentThread().interrupt();

        // when / then
        assertThatThrownBy(() -> extractor.extractTasks(request, NOW))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The analysis was interrupted");
        assertThat(Thread.interrupted()).isTrue();
        never.countDown();
    }

    @Test
    void thatTheAnswerShouldResultIntoItsValidAppointmentsOnly() {
        // given
        answer("""
                [{"title": "Dentist", "start": "2026-12-08T10:00:00Z", "end": "2026-12-08T11:00:00Z", "allDay": false,
                  "location": "Main street"},
                 {"title": " ", "start": "2026-12-08T10:00:00Z", "allDay": false},
                 {"title": "No start", "allDay": false},
                 {"start": "2026-12-08T10:00:00Z", "allDay": true},
                 null]""");

        // when
        var appointments = extractor.extractAppointments(request, NOW);

        // then
        assertThat(appointments).singleElement().satisfies(appointment -> {
            assertThat(appointment.title()).isEqualTo("Dentist");
            assertThat(appointment.location()).isEqualTo("Main street");
            assertThat(appointment.start()).isEqualTo("2026-12-08T10:00:00Z");
        });
    }

    @Test
    void thatTheAnswerShouldResultIntoItsValidNotesOnly() {
        // given
        answer("""
                [{"title": "Trip", "summary": "Ideas for the trip"},
                 {"title": " ", "summary": "No title"},
                 {"title": "No summary"},
                 {"title": "Blank summary", "summary": " "},
                 {"summary": "Missing title"},
                 null]""");

        // when
        var notes = extractor.extractNotes(request, NOW);

        // then
        assertThat(notes).singleElement().satisfies(note -> {
            assertThat(note.title()).isEqualTo("Trip");
            assertThat(note.summary()).isEqualTo("Ideas for the trip");
        });
    }

    @Test
    void thatTheKnownTagsShouldBePartOfThePromptOrNoneYet() {
        // given
        answer("[]");
        var withTags = new AnalysisRequestDto(request.inputId(), "Buy milk", request.type(), null, "claude", "key",
                java.util.Set.of(), List.of("home", "work"), null, List.of(), null, "user");

        // when
        extractor.extractTasks(withTags, NOW);
        extractor.extractTasks(request, NOW);

        // then
        var prompts = org.mockito.ArgumentCaptor.forClass(Prompt.class);
        org.mockito.Mockito.verify(chatModel, org.mockito.Mockito.times(2)).call(prompts.capture());
        assertThat(prompts.getAllValues().get(0).getContents()).contains("known: home, work");
        assertThat(prompts.getAllValues().get(1).getContents()).contains("known: (none yet)");
    }

    @Test
    void thatTheDecisionOfTheAnswerShouldBeReturnedWithTheProjectsInThePrompt() {
        // given
        var id = UUID.randomUUID();
        var withProjects = new AnalysisRequestDto(request.inputId(), "Pack boxes", request.type(), null, "claude", "key",
                java.util.Set.of(), List.of(), null, List.of(
                        new de.kirchrath.andy.platform.api.ProjectOptionDto(id, "Moving", "New flat"),
                        new de.kirchrath.andy.platform.api.ProjectOptionDto(UUID.randomUUID(), "Taxes", null)), null, "user");
        answer("{\"projectId\": \"" + id + "\"}");

        // when
        var decision = extractor.decideProject(withProjects);

        // then
        assertThat(decision.projectId()).isEqualTo(id.toString());
        assertThat(decision.proposal()).isNull();
        var prompts = org.mockito.ArgumentCaptor.forClass(Prompt.class);
        org.mockito.Mockito.verify(chatModel).call(prompts.capture());
        assertThat(prompts.getValue().getContents()).contains(id + ": Moving - New flat", ": Taxes", "Pack boxes");
    }

    @Test
    void thatAProposalOrNoProjectsShouldBeHandled() {
        // given
        answer("{\"proposal\": {\"name\": \"Moving\", \"description\": \"New flat\"}}");

        // when
        var decision = extractor.decideProject(request);

        // then
        assertThat(decision.projectId()).isNull();
        assertThat(decision.proposal().name()).isEqualTo("Moving");
        var prompts = org.mockito.ArgumentCaptor.forClass(Prompt.class);
        org.mockito.Mockito.verify(chatModel).call(prompts.capture());
        assertThat(prompts.getValue().getContents()).contains("Projects: (none yet)");
        answer("null");
        assertThat(extractor.decideProject(request)).isNull();
    }

    private void answer(String json) {
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage(json)))));
    }
}
