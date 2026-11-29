package de.kirchrath.andy.core.converter;

import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.core.data.entity.NoteElement;
import de.kirchrath.andy.core.data.entity.OutboundEvent;
import de.kirchrath.andy.core.dto.NoteEventDataDto;
import de.kirchrath.andy.core.dto.NoteEventDto;

@Component
public class NoteElementConverter {

    private final NoteElementMapper noteElementMapper;

    public NoteElementConverter(NoteElementMapper noteElementMapper) {
        this.noteElementMapper = noteElementMapper;
    }

    public NoteElement toEntity(UUID outboundEventId, NoteEventDataDto data) {
        return noteElementMapper.toEntity(outboundEventId, data);
    }

    public NoteEventDto toEventDto(OutboundEvent outboundEvent, NoteElement element) {
        return noteElementMapper.toEventDto(outboundEvent, element);
    }
}
