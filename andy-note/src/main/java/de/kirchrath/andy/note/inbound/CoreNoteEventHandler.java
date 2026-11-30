package de.kirchrath.andy.note.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.events.EventHandler;
import de.kirchrath.andy.note.dto.core.NoteEventDto;
import de.kirchrath.andy.note.services.CoreNoteApplicationService;

/** Note events of andy-core; failures are retried via the retry topic and end up in the DLT (see KafkaConfig). */
@Component
public class CoreNoteEventHandler {

    private final CoreNoteApplicationService coreNoteApplicationService;

    public CoreNoteEventHandler(CoreNoteApplicationService coreNoteApplicationService) {
        this.coreNoteApplicationService = coreNoteApplicationService;
    }

    @EventHandler(topics = "${app.kafka.topics.core-note}")
    public void handle(NoteEventDto event) {
        coreNoteApplicationService.process(event);
    }
}
