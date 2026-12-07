package de.kirchrath.andy.analysis.outbound;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.api.AnalysisTaskEventDto;
import de.kirchrath.andy.analysis.config.AnalysisTopicProperties;
import de.kirchrath.andy.analysis.dto.ExtractedTaskDto;
import de.kirchrath.andy.platform.api.EventPublisher;

/** Publishes the tasks found in an input; the id of a task derives from the input and its position, so a repeat is no duplicate. */
@Component
public class AnalysisTaskPublisher {

    private final EventPublisher eventPublisher;
    private final AnalysisTopicProperties topics;

    public AnalysisTaskPublisher(EventPublisher eventPublisher, AnalysisTopicProperties topics) {
        this.eventPublisher = eventPublisher;
        this.topics = topics;
    }

    public void publish(UUID inputId, int position, ExtractedTaskDto task) {
        var id = UUID.nameUUIDFromBytes((inputId + ":" + position).getBytes(StandardCharsets.UTF_8));
        eventPublisher.publish(topics.analysisTask(), id, new AnalysisTaskEventDto(id, inputId, task.title().strip(),
                task.description(), task.dueDate(), task.priority()));
    }
}
