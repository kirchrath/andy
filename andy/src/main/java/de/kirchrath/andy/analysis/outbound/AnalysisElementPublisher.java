package de.kirchrath.andy.analysis.outbound;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.api.AnalysisAppointmentEventDto;
import de.kirchrath.andy.analysis.api.AnalysisNoteEventDto;
import de.kirchrath.andy.analysis.api.AnalysisTaskEventDto;
import de.kirchrath.andy.analysis.config.AnalysisTopicProperties;
import de.kirchrath.andy.analysis.dto.ExtractedAppointmentDto;
import de.kirchrath.andy.analysis.dto.ExtractedNoteDto;
import de.kirchrath.andy.analysis.dto.ExtractedTaskDto;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.TagNames;

/**
 * Publishes the elements found in an input. The id of an element derives from the input, its type and its position, so an
 * analysis repeated after a failure creates no duplicates.
 */
@Component
public class AnalysisElementPublisher {

    /** How many tags the AI may give an element. */
    private static final int MAX_TAGS = 10;

    private final EventPublisher eventPublisher;
    private final AnalysisTopicProperties topics;

    public AnalysisElementPublisher(EventPublisher eventPublisher, AnalysisTopicProperties topics) {
        this.eventPublisher = eventPublisher;
        this.topics = topics;
    }

    public void publishTask(UUID inputId, UUID projectId, int position, ExtractedTaskDto task) {
        var id = idOf(inputId, "task", position);
        eventPublisher.publish(topics.analysisTask(), id, new AnalysisTaskEventDto(id, inputId, task.title().strip(),
                task.description(), task.dueDate(), task.priority(), TagNames.normalize(task.tags(), MAX_TAGS), projectId));
    }

    public void publishAppointment(UUID inputId, UUID projectId, int position, ExtractedAppointmentDto appointment) {
        var id = idOf(inputId, "appointment", position);
        eventPublisher.publish(topics.analysisAppointment(), id, new AnalysisAppointmentEventDto(id, inputId,
                appointment.title().strip(), appointment.start(), appointment.end(), appointment.allDay(),
                appointment.location(), appointment.description(), TagNames.normalize(appointment.tags(), MAX_TAGS), projectId));
    }

    public void publishNote(UUID inputId, UUID projectId, int position, ExtractedNoteDto note) {
        var id = idOf(inputId, "note", position);
        eventPublisher.publish(topics.analysisNote(), id,
                new AnalysisNoteEventDto(id, inputId, note.title().strip(), note.summary().strip(),
                        TagNames.normalize(note.tags(), MAX_TAGS), projectId));
    }

    private static UUID idOf(UUID inputId, String type, int position) {
        return UUID.nameUUIDFromBytes((inputId + ":" + type + ":" + position).getBytes(StandardCharsets.UTF_8));
    }
}
