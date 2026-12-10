package de.kirchrath.andy.note.inbound;

import java.util.List;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.note.api.NoteEventSource;
import de.kirchrath.andy.note.services.NoteApplicationService;

@Component
public class NoteEventSourceProvider implements NoteEventSource {

    private final NoteApplicationService applicationService;

    public NoteEventSourceProvider(NoteApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @Override
    public List<NoteEventDto> events() {
        return applicationService.events();
    }
}
