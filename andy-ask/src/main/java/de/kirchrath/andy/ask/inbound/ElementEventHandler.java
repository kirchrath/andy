package de.kirchrath.andy.ask.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.events.EventHandler;
import de.kirchrath.andy.ask.dto.alert.AlertEventDto;
import de.kirchrath.andy.ask.dto.shopping.ShoppingItemEventDto;
import de.kirchrath.andy.ask.dto.appointment.AppointmentEventDto;
import de.kirchrath.andy.ask.dto.note.NoteEventDto;
import de.kirchrath.andy.ask.dto.project.ProjectEventDto;
import de.kirchrath.andy.ask.dto.task.TaskEventDto;
import de.kirchrath.andy.ask.services.AskProjectionApplicationService;

/**
 * Tasks, notes, appointments and alerts of the element services and projects of andy-project; failures are retried via
 * the retry topic of the topic and end up in the DLT (see KafkaConfig).
 */
@Component
public class ElementEventHandler {

    private final AskProjectionApplicationService askProjectionApplicationService;

    public ElementEventHandler(AskProjectionApplicationService askProjectionApplicationService) {
        this.askProjectionApplicationService = askProjectionApplicationService;
    }

    @EventHandler(topics = "${app.kafka.topics.task}")
    public void handle(TaskEventDto event) {
        askProjectionApplicationService.process(event);
    }

    @EventHandler(
            topics = "${app.kafka.topics.note}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.note}")
    public void handle(NoteEventDto event) {
        askProjectionApplicationService.process(event);
    }

    @EventHandler(
            topics = "${app.kafka.topics.appointment}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.appointment}")
    public void handle(AppointmentEventDto event) {
        askProjectionApplicationService.process(event);
    }

    @EventHandler(
            topics = "${app.kafka.topics.alert}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.alert}")
    public void handle(AlertEventDto event) {
        askProjectionApplicationService.process(event);
    }

    @EventHandler(
            topics = "${app.kafka.topics.shopping-item}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.shopping-item}")
    public void handle(ShoppingItemEventDto event) {
        askProjectionApplicationService.process(event);
    }

    @EventHandler(
            topics = "${app.kafka.topics.project}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.project}")
    public void handle(ProjectEventDto event) {
        askProjectionApplicationService.process(event);
    }
}
