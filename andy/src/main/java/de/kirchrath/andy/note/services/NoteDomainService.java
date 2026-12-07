package de.kirchrath.andy.note.services;

import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.analysis.api.AnalysisNoteEventDto;
import de.kirchrath.andy.note.api.NoteStatusDto;
import de.kirchrath.andy.note.converter.NoteConverter;
import de.kirchrath.andy.note.data.entity.Note;
import de.kirchrath.andy.note.data.entity.NoteStatus;
import de.kirchrath.andy.note.data.repository.NoteRepository;
import de.kirchrath.andy.note.dto.NoteDto;
import de.kirchrath.andy.note.dto.NoteListDto;
import de.kirchrath.andy.note.dto.NoteUpdateDto;
import de.kirchrath.andy.note.exception.NoteNotFoundException;
import de.kirchrath.andy.note.exception.NoteVersionConflictException;
import de.kirchrath.andy.platform.api.TimeProvider;

/** The notes of the tenant of the context. */
@Service
@Transactional
public class NoteDomainService {

    /** The newest first. */
    private static final Sort LIST_ORDER = Sort.by(Sort.Order.desc("createdDate"), Sort.Order.asc("id"));

    private final NoteRepository noteRepository;
    private final NoteConverter noteConverter;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;

    public NoteDomainService(NoteRepository noteRepository, NoteConverter noteConverter, TimeProvider timeProvider,
            ApplicationEventPublisher eventPublisher) {
        this.noteRepository = noteRepository;
        this.noteConverter = noteConverter;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
    }

    /** Creates the note the analysis found; an event delivered again (same note id) changes nothing. */
    public void createFromAnalysis(AnalysisNoteEventDto event) {
        if (noteRepository.existsById(event.id())) {
            return;
        }
        save(noteConverter.toNewNote(event));
    }

    @Transactional(readOnly = true)
    public NoteListDto listNotes(NoteStatusDto status, Pageable pageable) {
        var pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), LIST_ORDER);
        var notes = status == null
                ? noteRepository.findAll(pageRequest)
                : noteRepository.findByStatus(noteConverter.toEntity(status), pageRequest);
        var items = notes.getContent().stream().map(noteConverter::toListItemDto).toList();
        return new NoteListDto(items, notes.getTotalPages(), notes.getTotalElements());
    }

    @Transactional(readOnly = true)
    public NoteDto getNote(UUID id) {
        return noteConverter.toDto(findNote(id));
    }

    public NoteDto updateNote(UUID id, NoteUpdateDto update) {
        var note = findNote(id);
        if (!note.version().equals(update.version())) {
            throw new NoteVersionConflictException(id, update.version(), note.version());
        }
        return save(noteConverter.applyUpdate(note, update));
    }

    public NoteDto archiveNote(UUID id) {
        var note = findNote(id);
        if (note.status() == NoteStatus.ARCHIVED) {
            return noteConverter.toDto(note);
        }
        return save(note.toBuilder().status(NoteStatus.ARCHIVED).archivedDate(timeProvider.now()).edited(true).build());
    }

    public NoteDto restoreNote(UUID id) {
        var note = findNote(id);
        if (note.status() == NoteStatus.ACTIVE) {
            return noteConverter.toDto(note);
        }
        return save(note.toBuilder().status(NoteStatus.ACTIVE).archivedDate(null).edited(true).build());
    }

    private Note findNote(UUID id) {
        return noteRepository.findById(id).orElseThrow(() -> new NoteNotFoundException(id));
    }

    private NoteDto save(Note note) {
        var saved = noteRepository.save(note);
        eventPublisher.publishEvent(new NoteChangedEvent(noteConverter.toEventDto(saved)));
        return noteConverter.toDto(saved);
    }
}
