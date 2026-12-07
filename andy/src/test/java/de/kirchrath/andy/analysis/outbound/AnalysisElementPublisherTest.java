package de.kirchrath.andy.analysis.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import de.kirchrath.andy.analysis.api.AnalysisAppointmentEventDto;
import de.kirchrath.andy.analysis.api.AnalysisTaskEventDto;
import de.kirchrath.andy.analysis.api.AnalysisTaskPriorityDto;
import de.kirchrath.andy.analysis.config.AnalysisTopicProperties;
import de.kirchrath.andy.analysis.dto.ExtractedAppointmentDto;
import de.kirchrath.andy.analysis.dto.ExtractedTaskDto;
import de.kirchrath.andy.platform.api.EventPublisher;

class AnalysisElementPublisherTest {

    private final EventPublisher eventPublisher = mock(EventPublisher.class);
    private final AnalysisElementPublisher publisher = new AnalysisElementPublisher(eventPublisher,
            new AnalysisTopicProperties("job", "task", "appointment"));

    @Test
    void thatTheSamePositionOfTheSameInputShouldResultIntoTheSameTaskIdAndOtherPositionsIntoOtherOnes() {
        // given
        var inputId = UUID.randomUUID();
        var task = new ExtractedTaskDto(" Buy milk ", "2 l", null, AnalysisTaskPriorityDto.HIGH);

        // when
        publisher.publishTask(inputId, 0, task);
        publisher.publishTask(inputId, 0, task);
        publisher.publishTask(inputId, 1, task);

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

    @Test
    void thatAnAppointmentShouldResultIntoItsOwnIdThatDiffersFromTheTaskIdOfTheSamePosition() {
        // given
        var inputId = UUID.randomUUID();
        var start = OffsetDateTime.parse("2026-12-08T10:00:00Z");
        var appointment = new ExtractedAppointmentDto(" Dentist ", start, null, false, "Main street", null);

        // when
        publisher.publishAppointment(inputId, 0, appointment);
        publisher.publishTask(inputId, 0, new ExtractedTaskDto("Task", null, null, AnalysisTaskPriorityDto.LOW));

        // then
        var events = ArgumentCaptor.forClass(Object.class);
        var ids = ArgumentCaptor.forClass(UUID.class);
        verify(eventPublisher).publish(eq("appointment"), ids.capture(), events.capture());
        var published = (AnalysisAppointmentEventDto) events.getValue();
        assertThat(published).extracting(AnalysisAppointmentEventDto::id, AnalysisAppointmentEventDto::inputId,
                AnalysisAppointmentEventDto::title, AnalysisAppointmentEventDto::start,
                AnalysisAppointmentEventDto::location)
                .containsExactly(ids.getValue(), inputId, "Dentist", start, "Main street");
        verify(eventPublisher).publish(eq("task"), org.mockito.ArgumentMatchers.argThat(id -> !id.equals(ids.getValue())),
                org.mockito.ArgumentMatchers.any());
    }
}
