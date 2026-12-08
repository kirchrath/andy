package de.kirchrath.andy.note.converter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.note.api.NoteDataDto;
import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.note.api.NoteStatusDto;
import de.kirchrath.andy.note.data.entity.Note;
import de.kirchrath.andy.note.data.entity.NoteStatus;
import de.kirchrath.andy.note.dto.NoteDto;
import de.kirchrath.andy.note.dto.NoteListItemDto;
import de.kirchrath.andy.platform.api.AuditDto;
import de.kirchrath.andy.platform.api.ElementOriginDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface NoteMapper {

    @Mapping(target = "origin", source = ".",
            conditionExpression = "java(note.originSourceId() != null || note.originFrom() != null || note.originSubject() != null)")
    NoteDataDto toDataDto(Note note);

    AuditDto toAuditDto(Note note);

    @Mapping(target = "data", source = "note")
    @Mapping(target = "audit", source = "note")
    NoteDto toDto(Note note);

    @Mapping(target = "audit", source = "note")
    @Mapping(target = "data", source = "note")
    NoteEventDto toEventDto(Note note);

    NoteListItemDto toListItemDto(Note note);

    @Mapping(target = "sourceId", source = "originSourceId")
    @Mapping(target = "from", source = "originFrom")
    @Mapping(target = "subject", source = "originSubject")
    ElementOriginDto toOriginDto(Note note);

    NoteStatus toEntity(NoteStatusDto status);
}
