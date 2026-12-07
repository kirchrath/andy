package de.kirchrath.andy.analysis.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import de.kirchrath.andy.analysis.api.AnalysisTaskEventDto;
import de.kirchrath.andy.analysis.api.AnalysisTaskPriorityDto;
import de.kirchrath.andy.analysis.config.AnalysisTopicProperties;
import de.kirchrath.andy.analysis.dto.ExtractedTaskDto;
import de.kirchrath.andy.platform.api.EventPublisher;

class AnalysisTaskPublisherTest {

    private final EventPublisher eventPublisher = mock(EventPublisher.class);
    private final AnalysisTaskPublisher publisher =
            new AnalysisTaskPublisher(eventPublisher, new AnalysisTopicProperties("job", "task"));

    @Test
    void thatTheSamePositionOfTheSameInputShouldResultIntoTheSameTaskIdAndOtherPositionsIntoOtherOnes() {
        // given
        var inputId = UUID.randomUUID();
        var task = new ExtractedTaskDto(" Buy milk ", "2 l", null, AnalysisTaskPriorityDto.HIGH);

        // when
        publisher.publish(inputId, 0, task);
        publisher.publish(inputId, 0, task);
        publisher.publish(inputId, 1, task);

        // then
        var events = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, org.mockito.Mockito.times(3)).publish(eq("task"), org.mockito.ArgumentMatchers.any(UUID.class),
                events.capture());
        var published = events.getAllValues().stream().map(AnalysisTaskEventDto.class::cast).toList();
        assertThat(published.get(0).id()).isEqualTo(published.get(1).id()).isNotEqualTo(published.get(2).id());
        assertThat(published.get(0)).extracting(AnalysisTaskEventDto::inputId, AnalysisTaskEventDto::title,
                AnalysisTaskEventDto::description, AnalysisTaskEventDto::priority)
                .containsExactly(inputId, "Buy milk", "2 l", AnalysisTaskPriorityDto.HIGH);
    }
}
