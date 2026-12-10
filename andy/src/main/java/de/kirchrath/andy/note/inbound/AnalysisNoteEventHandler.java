package de.kirchrath.andy.note.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.api.AnalysisNoteEventDto;
import de.kirchrath.andy.note.services.NoteApplicationService;
import de.kirchrath.andy.platform.api.EventHandler;

/** The notes the analysis found in the inputs of the tenant. */
@Component
public class AnalysisNoteEventHandler {

    private final NoteApplicationService applicationService;

    public AnalysisNoteEventHandler(NoteApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.analysis-note}",
            retryTopic = "${app.kafka.topics.analysis-note-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.analysis-note}")
    public void handle(AnalysisNoteEventDto event) {
        applicationService.createFromAnalysis(event);
    }
}
