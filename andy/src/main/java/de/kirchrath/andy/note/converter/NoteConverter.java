package de.kirchrath.andy.note.converter;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.api.AnalysisNoteEventDto;
import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.note.api.NoteStatusDto;
import de.kirchrath.andy.note.data.entity.Note;
import de.kirchrath.andy.note.data.entity.NoteSource;
import de.kirchrath.andy.note.data.entity.NoteStatus;
import de.kirchrath.andy.note.dto.NoteDto;
import de.kirchrath.andy.note.dto.NoteListItemDto;
import de.kirchrath.andy.note.dto.NoteUpdateDto;

@Component
public class NoteConverter {

    private final NoteMapper noteMapper;

    public NoteConverter(NoteMapper noteMapper) {
        this.noteMapper = noteMapper;
    }

    /** An active, unedited note of a manual input; the id comes from the event. */
    public Note toNewNote(AnalysisNoteEventDto event) {
        return Note.builder()
                .id(event.id())
                .source(event.origin() == null ? NoteSource.MANUAL : NoteSource.MAIL)
                .sourceId(event.inputId())
                .originSourceId(event.origin() == null ? null : event.origin().sourceId())
                .originFrom(event.origin() == null ? null : event.origin().from())
                .originSubject(event.origin() == null ? null : event.origin().subject())
                .triggeredBy(event.triggeredBy())
                .projectId(event.projectId())
                .title(event.title())
                .summary(event.summary())
                .status(NoteStatus.ACTIVE)
                .build();
    }

    /** The data edited by a member; the note counts as edited from now on. */
    public Note applyUpdate(Note note, NoteUpdateDto update) {
        return note.toBuilder().title(update.title()).summary(update.summary()).projectId(update.projectId())
                .edited(true).build();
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
}
