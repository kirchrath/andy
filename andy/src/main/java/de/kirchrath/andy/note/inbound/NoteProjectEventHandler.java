package de.kirchrath.andy.note.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.project.api.ProjectEventDto;
import de.kirchrath.andy.project.api.ProjectStatusDto;
import de.kirchrath.andy.note.services.NoteApplicationService;

/** Removes a rejected project from the notes that still carry it and were not edited. */
@Component
public class NoteProjectEventHandler {

    private final NoteApplicationService applicationService;

    public NoteProjectEventHandler(NoteApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.project}",
            retryTopic = "${app.kafka.topics.note-project-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.project}")
    public void handle(ProjectEventDto event) {
        if (event.data().status() == ProjectStatusDto.REJECTED) {
            applicationService.removeRejectedProject(event.id());
        }
    }
}
