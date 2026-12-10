package de.kirchrath.andy.tag.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.tag.services.TagApplicationService;
import de.kirchrath.andy.task.api.TaskEventDto;

/** Learns the tags from every change of a task, an appointment or a note of the tenant. */
@Component
public class ElementEventHandler {

    private final TagApplicationService applicationService;

    public ElementEventHandler(TagApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.task}",
            retryTopic = "${app.kafka.topics.tag-task-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.task}")
    public void handle(TaskEventDto event) {
        applicationService.learn(event.data().tags(), event.audit().lastModifiedDate());
    }

    @EventHandler(
            topics = "${app.kafka.topics.appointment}",
            retryTopic = "${app.kafka.topics.tag-appointment-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.appointment}")
    public void handle(AppointmentEventDto event) {
        applicationService.learn(event.data().tags(), event.audit().lastModifiedDate());
    }

    @EventHandler(
            topics = "${app.kafka.topics.note}",
            retryTopic = "${app.kafka.topics.tag-note-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.note}")
    public void handle(NoteEventDto event) {
        applicationService.learn(event.data().tags(), event.audit().lastModifiedDate());
    }
}
