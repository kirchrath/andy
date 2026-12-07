package de.kirchrath.andy.analysis.inbound;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.analysis.api.AnalysisTaskPriorityDto;
import de.kirchrath.andy.analysis.dto.AiProviderTypeDto;
import de.kirchrath.andy.analysis.dto.AnalysisJobDto;
import de.kirchrath.andy.analysis.dto.AnalysisRequestDto;
import de.kirchrath.andy.analysis.dto.ExtractedTaskDto;
import de.kirchrath.andy.analysis.outbound.AnalysisTaskPublisher;
import de.kirchrath.andy.analysis.outbound.TaskExtractor;
import de.kirchrath.andy.analysis.services.InputAnalysisApplicationService;
import de.kirchrath.andy.platform.api.TimeProvider;

class AnalysisJobHandlerTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-07T10:00:00Z");

    private final InputAnalysisApplicationService applicationService = mock(InputAnalysisApplicationService.class);
    private final TaskExtractor extractor = mock(TaskExtractor.class);
    private final AnalysisTaskPublisher publisher = mock(AnalysisTaskPublisher.class);
    private final TimeProvider timeProvider = mock(TimeProvider.class);
    private final AnalysisJobHandler handler =
            new AnalysisJobHandler(applicationService, extractor, publisher, timeProvider);

    private final UUID id = UUID.randomUUID();
    private final AnalysisRequestDto request =
            new AnalysisRequestDto(id, "text", AiProviderTypeDto.OPENAI, null, "gpt", "key");

    @Test
    void thatAJobWithoutRequestShouldResultIntoNothingDone() {
        // given
        when(applicationService.begin(id)).thenReturn(null);

        // when
        handler.handle(new AnalysisJobDto(id));

        // then
        verify(extractor, never()).extract(any(), any());
        verify(applicationService, never()).complete(any());
    }

    @Test
    void thatTheTasksOfTheAnswerShouldBePublishedByPositionAndTheInputCompleted() {
        // given
        var first = new ExtractedTaskDto("One", null, null, AnalysisTaskPriorityDto.LOW);
        var second = new ExtractedTaskDto("Two", null, null, AnalysisTaskPriorityDto.HIGH);
        when(timeProvider.now()).thenReturn(NOW);
        when(applicationService.begin(id)).thenReturn(request);
        when(extractor.extract(request, NOW)).thenReturn(List.of(first, second));

        // when
        handler.handle(new AnalysisJobDto(id));

        // then
        verify(publisher).publish(id, 0, first);
        verify(publisher).publish(id, 1, second);
        verify(applicationService).complete(id);
    }

    @Test
    void thatAFailingAnalysisShouldResultIntoAFailedAttemptAndNoCompletion() {
        // given
        when(timeProvider.now()).thenReturn(NOW);
        when(applicationService.begin(id)).thenReturn(request);
        when(extractor.extract(request, NOW)).thenThrow(new IllegalStateException("No answer"));

        // when
        handler.handle(new AnalysisJobDto(id));

        // then
        verify(applicationService).fail(id, "No answer");
        verify(applicationService, never()).complete(id);
    }
}
