package de.kirchrath.andy.note.converter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.note.data.entity.LifeArea;
import de.kirchrath.andy.note.data.entity.Note;
import de.kirchrath.andy.note.data.entity.OriginSource;
import de.kirchrath.andy.note.data.entity.NoteStatus;
import de.kirchrath.andy.note.dto.AuditDto;
import de.kirchrath.andy.note.dto.ElementOriginDto;
import de.kirchrath.andy.note.dto.LifeAreaDto;
import de.kirchrath.andy.note.dto.NoteDataDto;
import de.kirchrath.andy.note.dto.NoteDto;
import de.kirchrath.andy.note.dto.NoteEventDto;
import de.kirchrath.andy.note.dto.NoteListItemDto;
import de.kirchrath.andy.note.dto.NoteStatusDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface NoteMapper {

    @Mapping(target = "origin", source = ".", conditionExpression = "java(note.originSource() != null)")
    NoteDataDto toDataDto(Note note);

    AuditDto toAuditDto(Note note);

    @Mapping(target = "data", source = "note")
    @Mapping(target = "audit", source = "note")
    NoteDto toDto(Note note);

    @Mapping(target = "audit", source = "note")
    @Mapping(target = "data", source = "note")
    NoteEventDto toEventDto(Note note);

    NoteListItemDto toListItemDto(Note note);

    NoteStatus toEntity(NoteStatusDto status);


    LifeArea toEntity(LifeAreaDto area);

    LifeArea toEntity(de.kirchrath.andy.note.dto.core.LifeAreaDto area);

    @Mapping(target = "source", source = "originSource")
    @Mapping(target = "from", source = "originFrom")
    @Mapping(target = "subject", source = "originSubject")
    ElementOriginDto toOriginDto(Note note);

    OriginSource toEntity(de.kirchrath.andy.note.dto.core.InboundEventSourceDto source);
}
