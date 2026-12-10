package de.kirchrath.andy.target.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.target.services.TargetSyncApplicationService;

/** The notes of the tenant, to be copied to the targets of the members who triggered them. */
@Component
public class TargetNoteEventHandler {

    private final TargetSyncApplicationService applicationService;

    public TargetNoteEventHandler(TargetSyncApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.note}",
            retryTopic = "${app.kafka.topics.target-note-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.note}")
    public void handle(NoteEventDto event) {
        applicationService.collect(event);
    }
}
