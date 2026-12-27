package de.kirchrath.andy.analysis.inbound;

import de.kirchrath.andy.analysis.dto.InputElementDto;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.kirchrath.andy.analysis.dto.ProjectDecisionDto;
import de.kirchrath.andy.analysis.dto.ProjectSuggestionDto;
import de.kirchrath.andy.platform.api.ProjectOptionDto;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.kirchrath.andy.analysis.api.AnalysisTaskPriorityDto;
import de.kirchrath.andy.analysis.dto.AiProviderTypeDto;
import de.kirchrath.andy.analysis.dto.AnalysisJobDto;
import de.kirchrath.andy.analysis.dto.AnalysisRequestDto;
import de.kirchrath.andy.analysis.dto.ElementTypeDto;
import de.kirchrath.andy.analysis.dto.ExtractedAppointmentDto;
import de.kirchrath.andy.analysis.api.AnalysisShoppingActionDto;
import de.kirchrath.andy.analysis.dto.ExtractedContractDto;
import de.kirchrath.andy.analysis.dto.ExtractedInvoiceDto;
import de.kirchrath.andy.analysis.dto.ExtractedNoteDto;
import de.kirchrath.andy.analysis.dto.ExtractedShoppingDto;
import de.kirchrath.andy.analysis.dto.ExtractedTaskDto;
import de.kirchrath.andy.analysis.outbound.AiReachability;
import de.kirchrath.andy.analysis.outbound.AnalysisElementPublisher;
import de.kirchrath.andy.analysis.outbound.ElementExtractor;
import de.kirchrath.andy.analysis.outbound.Reachability;
import de.kirchrath.andy.analysis.services.InputAnalysisApplicationService;
import de.kirchrath.andy.platform.api.TimeProvider;

class AnalysisJobHandlerTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-07T10:00:00Z");

    private final InputAnalysisApplicationService applicationService = mock(InputAnalysisApplicationService.class);
    private final ElementExtractor extractor = mock(ElementExtractor.class);
    private final de.kirchrath.andy.analysis.outbound.PageReader pageReader = mock(de.kirchrath.andy.analysis.outbound.PageReader.class);
    private final AnalysisElementPublisher publisher = mock(AnalysisElementPublisher.class);
    private final TimeProvider timeProvider = mock(TimeProvider.class);
    private final AiReachability reachability = mock(AiReachability.class);
    private final AnalysisJobHandler handler =
            new AnalysisJobHandler(applicationService, extractor, publisher, timeProvider, pageReader, reachability);

    private final UUID id = UUID.randomUUID();
    private static final java.util.UUID PROJECT = java.util.UUID.randomUUID();

    private final AnalysisRequestDto request =
            new AnalysisRequestDto(id, "text", AiProviderTypeDto.OPENAI, null, "gpt", "key",
                    java.util.EnumSet.allOf(ElementTypeDto.class), java.util.List.of(), PROJECT, java.util.List.of(), null, "user");

    @BeforeEach
    void reachTheProvider() {
        when(reachability.check(any(), any())).thenReturn(Reachability.REACHABLE);
    }

    @Test
    void thatAnUnreachableProviderShouldResultIntoAWaitingInputWithoutAskingTheAi() {
        // given
        when(applicationService.begin(id)).thenReturn(request);
        when(reachability.check(AiProviderTypeDto.OPENAI, null)).thenReturn(Reachability.NOT_REACHABLE);

        // when
        handler.handle(new AnalysisJobDto(id));

        // then
        verify(applicationService).postpone(id, false);
        verify(applicationService, never()).fail(any(), any());
        verify(extractor, never()).extractTasks(any(), any());
    }

    @Test
    void thatAnUnknownAddressShouldResultIntoAWaitingInputThatNamesTheReason() {
        // given
        when(applicationService.begin(id)).thenReturn(request);
        when(reachability.check(AiProviderTypeDto.OPENAI, null)).thenReturn(Reachability.ADDRESS_UNKNOWN);

        // when
        handler.handle(new AnalysisJobDto(id));

        // then
        verify(applicationService).postpone(id, true);
    }

    @Test
    void thatAProviderSwitchedOffDuringTheAnalysisShouldResultIntoAWaitingInput() {
        // given
        when(timeProvider.now()).thenReturn(NOW);
        when(applicationService.begin(id)).thenReturn(request);
        when(reachability.check(AiProviderTypeDto.OPENAI, null)).thenReturn(Reachability.REACHABLE, Reachability.NOT_REACHABLE);
        when(extractor.extractTasks(request, NOW)).thenThrow(new IllegalStateException("No answer"));

        // when
        handler.handle(new AnalysisJobDto(id));

        // then
        verify(applicationService).postpone(id, false);
    }

    @Test
    void thatAProviderVanishingDuringTheAnalysisShouldResultIntoAWaitingInput() {
        // given
        when(timeProvider.now()).thenReturn(NOW);
        when(applicationService.begin(id)).thenReturn(request);
        when(reachability.check(AiProviderTypeDto.OPENAI, null)).thenReturn(Reachability.REACHABLE, Reachability.ADDRESS_UNKNOWN);
        when(extractor.extractTasks(request, NOW)).thenThrow(new IllegalStateException("No answer"));

        // when
        handler.handle(new AnalysisJobDto(id));

        // then
        verify(applicationService).postpone(id, true);
        verify(applicationService, never()).fail(any(), any());
        verify(applicationService, never()).complete(any(), any());
    }

    @Test
    void thatAJobWithoutRequestShouldResultIntoNothingDone() {
        // given
        when(applicationService.begin(id)).thenReturn(null);

        // when
        handler.handle(new AnalysisJobDto(id));

        // then
        verify(extractor, never()).extractTasks(any(), any());
        verify(applicationService, never()).complete(any(), any());
    }

    @Test
    void thatTheTasksOfTheAnswerShouldBePublishedByPositionAndTheInputCompleted() {
        // given
        var first = new ExtractedTaskDto("One", null, null, AnalysisTaskPriorityDto.LOW, null);
        var second = new ExtractedTaskDto("Two", null, null, AnalysisTaskPriorityDto.HIGH, null);
        when(timeProvider.now()).thenReturn(NOW);
        when(applicationService.begin(id)).thenReturn(request);
        var appointment = new ExtractedAppointmentDto("Dentist", NOW, null, false, null, null, null);
        when(extractor.extractTasks(request, NOW)).thenReturn(List.of(first, second));
        var note = new ExtractedNoteDto("Trip", "Ideas", null);
        when(extractor.extractAppointments(request, NOW)).thenReturn(List.of(appointment));
        when(extractor.extractNotes(request, NOW)).thenReturn(List.of(note));
        var foundFirst = new InputElementDto(ElementTypeDto.TASK, UUID.randomUUID(), "One");
        var foundSecond = new InputElementDto(ElementTypeDto.TASK, UUID.randomUUID(), "Two");
        var foundAppointment = new InputElementDto(ElementTypeDto.APPOINTMENT, UUID.randomUUID(), "Dentist");
        var foundNote = new InputElementDto(ElementTypeDto.NOTE, UUID.randomUUID(), "Trip");
        when(publisher.publishTask(id, PROJECT, null, "user", 0, first)).thenReturn(foundFirst);
        when(publisher.publishTask(id, PROJECT, null, "user", 1, second)).thenReturn(foundSecond);
        when(publisher.publishAppointment(id, PROJECT, null, "user", 0, appointment)).thenReturn(foundAppointment);
        when(publisher.publishNote(id, PROJECT, null, "user", 0, note)).thenReturn(foundNote);

        // when
        handler.handle(new AnalysisJobDto(id));

        // then
        verify(publisher).publishTask(id, PROJECT, null, "user", 0, first);
        verify(publisher).publishTask(id, PROJECT, null, "user", 1, second);
        verify(publisher).publishAppointment(id, PROJECT, null, "user", 0, appointment);
        verify(publisher).publishNote(id, PROJECT, null, "user", 0, note);
        verify(applicationService).complete(id, List.of(foundFirst, foundSecond, foundAppointment, foundNote));
    }

    @Test
    void thatAFailingAnalysisShouldResultIntoAFailedAttemptAndNoCompletion() {
        // given
        when(timeProvider.now()).thenReturn(NOW);
        when(applicationService.begin(id)).thenReturn(request);
        when(extractor.extractTasks(request, NOW)).thenThrow(new IllegalStateException("No answer"));

        // when
        handler.handle(new AnalysisJobDto(id));

        // then
        verify(applicationService).fail(id, "No answer");
        verify(applicationService, never()).complete(eq(id), any());
    }

    @Test
    void thatAFailingAppointmentAnalysisShouldResultIntoAFailedAttemptAfterTheTasksWerePublished() {
        // given
        var task = new ExtractedTaskDto("One", null, null, AnalysisTaskPriorityDto.LOW, null);
        when(timeProvider.now()).thenReturn(NOW);
        when(applicationService.begin(id)).thenReturn(request);
        when(extractor.extractTasks(request, NOW)).thenReturn(List.of(task));
        when(extractor.extractAppointments(request, NOW)).thenThrow(new IllegalStateException("Broken"));

        // when
        handler.handle(new AnalysisJobDto(id));

        // then
        verify(publisher).publishTask(id, PROJECT, null, "user", 0, task);
        verify(applicationService).fail(id, "Broken");
        verify(applicationService, never()).complete(eq(id), any());
    }

    @Test
    void thatAFailingNoteAnalysisShouldResultIntoAFailedAttempt() {
        // given
        when(timeProvider.now()).thenReturn(NOW);
        when(applicationService.begin(id)).thenReturn(request);
        when(extractor.extractNotes(request, NOW)).thenThrow(new IllegalStateException("Broken"));

        // when
        handler.handle(new AnalysisJobDto(id));

        // then
        verify(applicationService).fail(id, "Broken");
        verify(applicationService, never()).complete(eq(id), any());
    }

    @Test
    void thatTheShoppingInstructionsShouldBePublishedWithoutAProjectAndAFailureShouldFailTheAttempt() {
        // given
        var only = new AnalysisRequestDto(id, "text", AiProviderTypeDto.OPENAI, null, "gpt", "key",
                java.util.EnumSet.of(ElementTypeDto.SHOPPING), java.util.List.of(), PROJECT, java.util.List.of(), null, "user");
        var item = new ExtractedShoppingDto("Milk", 2, AnalysisShoppingActionDto.ADD);
        when(timeProvider.now()).thenReturn(NOW);
        when(applicationService.begin(id)).thenReturn(only);
        when(extractor.extractShopping(only, NOW)).thenReturn(List.of(item)).thenThrow(new IllegalStateException("Broken"));

        // when
        handler.handle(new AnalysisJobDto(id));
        handler.handle(new AnalysisJobDto(id));

        // then
        verify(publisher).publishShopping(id, "user", 0, item);
        verify(applicationService).complete(eq(id), any());
        verify(applicationService).fail(id, "Broken");
    }

    @Test
    void thatTheContractsShouldBePublishedWithoutAProjectAndAFailureShouldFailTheAttempt() {
        // given
        var only = new AnalysisRequestDto(id, "text", AiProviderTypeDto.OPENAI, null, "gpt", "key",
                java.util.EnumSet.of(ElementTypeDto.CONTRACT), java.util.List.of(), PROJECT, java.util.List.of(), null, "user");
        var contract = new ExtractedContractDto("Telekom", "Internet", null, null, null, null, null, null, null, null);
        when(timeProvider.now()).thenReturn(NOW);
        when(applicationService.begin(id)).thenReturn(only);
        when(extractor.extractContracts(only, NOW)).thenReturn(List.of(contract)).thenThrow(new IllegalStateException("Broken"));

        // when
        handler.handle(new AnalysisJobDto(id));
        handler.handle(new AnalysisJobDto(id));

        // then
        verify(publisher).publishContract(id, "user", 0, contract);
        verify(applicationService).complete(eq(id), any());
        verify(applicationService).fail(id, "Broken");
    }

    @Test
    void thatTheInvoicesShouldBePublishedWithoutAProjectAndAFailureShouldFailTheAttempt() {
        // given
        var only = new AnalysisRequestDto(id, "text", AiProviderTypeDto.OPENAI, null, "gpt", "key",
                java.util.EnumSet.of(ElementTypeDto.INVOICE), java.util.List.of(), PROJECT, java.util.List.of(), null, "user");
        var invoice = new ExtractedInvoiceDto("Telekom", null, null, null, null, null);
        when(timeProvider.now()).thenReturn(NOW);
        when(applicationService.begin(id)).thenReturn(only);
        when(extractor.extractInvoices(only, NOW)).thenReturn(List.of(invoice)).thenThrow(new IllegalStateException("Broken"));

        // when
        handler.handle(new AnalysisJobDto(id));
        handler.handle(new AnalysisJobDto(id));

        // then
        verify(publisher).publishInvoice(id, "user", 0, invoice);
        verify(applicationService).complete(eq(id), any());
        verify(applicationService).fail(id, "Broken");
    }

    @Test
    void thatOnlyTheActiveTypesShouldBeAskedFor() {
        // given
        var only = new AnalysisRequestDto(id, "text", AiProviderTypeDto.OPENAI, null, "gpt", "key",
                java.util.EnumSet.of(ElementTypeDto.NOTE), java.util.List.of(), null, java.util.List.of(), null, "user");
        var note = new ExtractedNoteDto("Trip", "Ideas", null);
        when(timeProvider.now()).thenReturn(NOW);
        when(applicationService.begin(id)).thenReturn(only);
        when(extractor.extractNotes(only, NOW)).thenReturn(List.of(note));

        // when
        handler.handle(new AnalysisJobDto(id));

        // then
        verify(extractor, never()).extractTasks(any(), any());
        verify(extractor, never()).extractAppointments(any(), any());
        verify(publisher).publishNote(id, null, null, "user", 0, note);
        verify(applicationService).complete(eq(id), any());
    }

    @Test
    void thatTheDecisionOfTheAiShouldChooseAnExistingProjectOrAnExistingNameOrProposeANewOne() {
        // given
        var moving = new ProjectOptionDto(UUID.randomUUID(), "Moving", null);
        var proposed = UUID.randomUUID();
        var note = new ExtractedNoteDto("Trip", "Ideas", null);
        var request = new AnalysisRequestDto(id, "text", AiProviderTypeDto.OPENAI, null, "gpt", "key",
                java.util.EnumSet.of(ElementTypeDto.NOTE), List.of(), null, List.of(moving), null, "user");
        when(timeProvider.now()).thenReturn(NOW);
        when(applicationService.begin(id)).thenReturn(request);
        when(extractor.extractNotes(request, NOW)).thenReturn(List.of(note));
        when(publisher.publishProject(eq(id), any())).thenReturn(proposed);
        var chosen = new ProjectDecisionDto(moving.id().toString(), null);
        var sameName = new ProjectDecisionDto(null, new ProjectSuggestionDto(" MOVING ", null));
        var invented = new ProjectDecisionDto(UUID.randomUUID().toString(), null);
        var blank = new ProjectDecisionDto("no id", new ProjectSuggestionDto(" ", null));
        var anew = new ProjectDecisionDto(null, new ProjectSuggestionDto("Taxes", "2026"));
        when(extractor.decideProject(request)).thenReturn(chosen, sameName, invented, blank, null, anew);

        // when
        for (var run = 0; run < 6; run++) {
            handler.handle(new AnalysisJobDto(id));
        }

        // then
        var order = org.mockito.Mockito.inOrder(publisher);
        order.verify(publisher, org.mockito.Mockito.times(2)).publishNote(id, moving.id(), null, "user", 0, note);
        order.verify(publisher, org.mockito.Mockito.times(3)).publishNote(id, null, null, "user", 0, note);
        order.verify(publisher).publishNote(id, proposed, null, "user", 0, note);
        verify(publisher).publishProject(id, anew.proposal());
        verify(publisher, org.mockito.Mockito.times(1)).publishProject(any(), any());
    }

    @Test
    void thatAProjectChosenByTheMemberShouldNotBeDecidedByTheAi() {
        // given
        when(timeProvider.now()).thenReturn(NOW);
        when(applicationService.begin(id)).thenReturn(request);

        // when
        handler.handle(new AnalysisJobDto(id));

        // then
        verify(extractor, never()).decideProject(any());
        verify(publisher, never()).publishProject(any(), any());
    }

    @Test
    void thatAnInputThatIsOneLinkShouldBeAnalyzedWithTheTextOfItsPage() {
        // given
        var link = new AnalysisRequestDto(id, "https://example.org/a", AiProviderTypeDto.OPENAI, null, "gpt", "key",
                java.util.EnumSet.of(ElementTypeDto.NOTE), List.of(), PROJECT, List.of(), null, "user");
        when(timeProvider.now()).thenReturn(NOW);
        when(applicationService.begin(id)).thenReturn(link);
        when(pageReader.read(java.net.URI.create("https://example.org/a"))).thenReturn("Roof\n\nRenovation");
        var analyzed = org.mockito.ArgumentCaptor.forClass(AnalysisRequestDto.class);
        when(extractor.extractNotes(analyzed.capture(), eq(NOW))).thenReturn(List.of());

        // when
        handler.handle(new AnalysisJobDto(id));

        // then
        org.assertj.core.api.Assertions.assertThat(analyzed.getValue().text()).isEqualTo("https://example.org/a\n\nRoof\n\nRenovation");
        verify(applicationService).complete(eq(id), any());
    }

    @Test
    void thatAPageThatCannotBeReadShouldResultIntoAFailedAnalysis() {
        // given
        var link = new AnalysisRequestDto(id, "https://example.org/a", AiProviderTypeDto.OPENAI, null, "gpt", "key",
                java.util.EnumSet.of(ElementTypeDto.NOTE), List.of(), PROJECT, List.of(), null, "user");
        when(applicationService.begin(id)).thenReturn(link);
        when(pageReader.read(any())).thenThrow(new de.kirchrath.andy.analysis.exception.PageUnavailableException("The page answered with status 404"));

        // when
        handler.handle(new AnalysisJobDto(id));

        // then
        verify(applicationService).fail(id, "The page answered with status 404");
        verify(extractor, never()).extractNotes(any(), any());
    }
}
