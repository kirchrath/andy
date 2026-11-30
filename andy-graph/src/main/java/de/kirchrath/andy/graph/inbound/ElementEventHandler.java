package de.kirchrath.andy.graph.inbound;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.graph.dto.alert.AlertEventDto;
import de.kirchrath.andy.graph.dto.appointment.AppointmentEventDto;
import de.kirchrath.andy.graph.dto.note.NoteEventDto;
import de.kirchrath.andy.graph.dto.project.ProjectEventDto;
import de.kirchrath.andy.graph.dto.task.TaskEventDto;
import de.kirchrath.andy.graph.services.GraphProjectionApplicationService;

/**
 * Tasks, notes, appointments and alerts of the element services and projects of andy-project; failures are retried via
 * the retry topic of the topic and end up in the DLT (see KafkaConfig).
 */
@Component
public class ElementEventHandler {

    private final GraphProjectionApplicationService graphProjectionApplicationService;

    public ElementEventHandler(GraphProjectionApplicationService graphProjectionApplicationService) {
        this.graphProjectionApplicationService = graphProjectionApplicationService;
    }

    @KafkaListener(topics = "${app.kafka.topics.task}")
    public void handle(TaskEventDto event) {
        graphProjectionApplicationService.process(event);
    }

    @KafkaListener(
            topics = "${app.kafka.topics.note}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.note}")
    public void handle(NoteEventDto event) {
        graphProjectionApplicationService.process(event);
    }

    @KafkaListener(
            topics = "${app.kafka.topics.appointment}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.appointment}")
    public void handle(AppointmentEventDto event) {
        graphProjectionApplicationService.process(event);
    }

    @KafkaListener(
            topics = "${app.kafka.topics.alert}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.alert}")
    public void handle(AlertEventDto event) {
        graphProjectionApplicationService.process(event);
    }

    @KafkaListener(
            topics = "${app.kafka.topics.project}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.project}")
    public void handle(ProjectEventDto event) {
        graphProjectionApplicationService.process(event);
    }
}
