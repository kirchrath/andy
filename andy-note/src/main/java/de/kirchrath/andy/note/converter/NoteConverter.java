package de.kirchrath.andy.note.converter;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.note.data.entity.LifeArea;
import de.kirchrath.andy.note.data.entity.Note;
import de.kirchrath.andy.note.data.entity.NoteSource;
import de.kirchrath.andy.note.data.entity.NoteStatus;
import de.kirchrath.andy.note.dto.LifeAreaDto;
import de.kirchrath.andy.note.dto.NoteDto;
import de.kirchrath.andy.note.dto.NoteEventDto;
import de.kirchrath.andy.note.dto.NoteListItemDto;
import de.kirchrath.andy.note.dto.NoteStatusDto;
import de.kirchrath.andy.note.dto.NoteUpdateDto;
import de.kirchrath.andy.note.dto.core.NoteEventDataDto;

@Component
public class NoteConverter {

    private final NoteMapper noteMapper;

    public NoteConverter(NoteMapper noteMapper) {
        this.noteMapper = noteMapper;
    }

    /** A new, unedited and active note from a note event of andy-core. */
    public Note fromCore(de.kirchrath.andy.note.dto.core.NoteEventDto event, UUID projectId) {
        var origin = event.getOrigin();
        return applyCore(Note.builder()
                .source(NoteSource.CORE)
                .sourceId(event.getId())
                .originSource(origin == null ? null : noteMapper.toEntity(origin.getSource()))
                .originFrom(origin == null ? null : origin.getFrom())
                .originSubject(origin == null ? null : origin.getSubject())
                .area(noteMapper.toEntity(event.getArea()))
                .status(NoteStatus.ACTIVE)
                .edited(false)
                .build(), event, projectId);
    }

    /**
     * The data of a newer note event of andy-core; status, origin and audit stay. {@code projectId} is the project the
     * service accepts for the note.
     */
    public Note applyCore(Note note, de.kirchrath.andy.note.dto.core.NoteEventDto event, UUID projectId) {
        NoteEventDataDto data = event.getData();
        return note.toBuilder()
                .title(data.getTitle())
                .summary(data.getSummary())
                .projectId(projectId)
                .build();
    }

    /** The data edited by the user; the note counts as edited from now on. */
    public Note applyUpdate(Note note, NoteUpdateDto update) {
        return note.toBuilder()
                .title(update.title())
                .summary(update.summary())
                .projectId(update.projectId())
                .edited(true)
                .build();
    }

    public NoteDto toDto(Note note) {
        return noteMapper.toDto(note);
    }

    public NoteEventDto toEventDto(Note note) {
        return noteMapper.toEventDto(note);
    }

    public NoteListItemDto toListItemDto(Note note) {
        return noteMapper.toListItemDto(note);
    }

    public NoteStatus toEntity(NoteStatusDto status) {
        return noteMapper.toEntity(status);
    }

    /** The given areas, or all areas without any. */
    public Set<LifeArea> toAreas(List<LifeAreaDto> areas) {
        return areas.isEmpty()
                ? Set.of(LifeArea.values())
                : areas.stream().map(noteMapper::toEntity).collect(Collectors.toUnmodifiableSet());
    }
}
