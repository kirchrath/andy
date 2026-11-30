package de.kirchrath.andy.core.inbound;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.core.dto.alert.AlertEventDto;
import de.kirchrath.andy.core.dto.appointment.AppointmentEventDto;
import de.kirchrath.andy.core.dto.note.NoteEventDto;
import de.kirchrath.andy.core.dto.task.TaskEventDto;
import de.kirchrath.andy.core.services.ElementTagApplicationService;

/**
 * Tasks, notes, appointments and alerts of the element services: only their tags are of interest, they are offered to
 * the AI for later analyses. Failures are retried via the retry topic and end up in the DLT (see KafkaConfig).
 */
@Component
public class ElementEventHandler {

    private final ElementTagApplicationService elementTagApplicationService;

    public ElementEventHandler(ElementTagApplicationService elementTagApplicationService) {
        this.elementTagApplicationService = elementTagApplicationService;
    }

    @KafkaListener(
            topics = "${app.kafka.topics.task-changes}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.task-changes}")
    public void handle(TaskEventDto event) {
        elementTagApplicationService.learn(event.getData().getArea().name(), event.getData().getTags());
    }

    @KafkaListener(
            topics = "${app.kafka.topics.note-changes}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.note-changes}")
    public void handle(NoteEventDto event) {
        elementTagApplicationService.learn(event.getData().getArea().name(), event.getData().getTags());
    }

    @KafkaListener(
            topics = "${app.kafka.topics.appointment-changes}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.appointment-changes}")
    public void handle(AppointmentEventDto event) {
        elementTagApplicationService.learn(event.getData().getArea().name(), event.getData().getTags());
    }

    @KafkaListener(
            topics = "${app.kafka.topics.alert-changes}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.alert-changes}")
    public void handle(AlertEventDto event) {
        elementTagApplicationService.learn(event.getData().getArea().name(), event.getData().getTags());
    }
}
