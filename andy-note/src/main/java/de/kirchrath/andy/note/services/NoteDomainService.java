package de.kirchrath.andy.note.services;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.note.converter.NoteConverter;
import de.kirchrath.andy.note.data.entity.LifeArea;
import de.kirchrath.andy.note.data.entity.Note;
import de.kirchrath.andy.note.data.entity.NoteStatus;
import de.kirchrath.andy.note.data.entity.ProjectStatus;
import de.kirchrath.andy.note.data.repository.NoteRepository;
import de.kirchrath.andy.note.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.note.dto.LifeAreaDto;
import de.kirchrath.andy.note.dto.NoteDto;
import de.kirchrath.andy.note.dto.NoteListDto;
import de.kirchrath.andy.note.dto.NoteStatusDto;
import de.kirchrath.andy.note.dto.NoteUpdateDto;
import de.kirchrath.andy.note.exception.NoteNotFoundException;
import de.kirchrath.andy.note.exception.ProjectNotAllowedException;
import de.kirchrath.andy.note.exception.NoteVersionConflictException;

@Service
@Transactional
public class NoteDomainService {

    /** Newest first. */
    private static final Sort LIST_ORDER = Sort.by(Sort.Order.desc(Note::createdDate));

    private final NoteRepository noteRepository;
    private final ProjectProjectionRepository projectProjectionRepository;
    private final NoteConverter noteConverter;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;

    public NoteDomainService(
            NoteRepository noteRepository,
            ProjectProjectionRepository projectProjectionRepository,
            NoteConverter noteConverter,
            TimeProvider timeProvider,
            ApplicationEventPublisher eventPublisher) {
        this.noteRepository = noteRepository;
        this.projectProjectionRepository = projectProjectionRepository;
        this.noteConverter = noteConverter;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public NoteListDto listNotes(NoteStatusDto status, List<LifeAreaDto> areas, UUID project, Pageable pageable) {
        var pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), LIST_ORDER);
        var lifeAreas = noteConverter.toAreas(areas);
        var notes = findNotes(status, lifeAreas, project, pageRequest);
        return new NoteListDto(
                notes.map(noteConverter::toListItemDto).getContent(), notes.getTotalPages(), notes.getTotalElements());
    }

    private Page<Note> findNotes(NoteStatusDto status, Set<LifeArea> areas, UUID project, Pageable pageable) {
        if (project == null) {
            return status == null
                    ? noteRepository.findByAreaIn(areas, pageable)
                    : noteRepository.findByStatusAndAreaIn(noteConverter.toEntity(status), areas, pageable);
        }
        return status == null
                ? noteRepository.findByAreaInAndProjectId(areas, project, pageable)
                : noteRepository.findByStatusAndAreaInAndProjectId(
                        noteConverter.toEntity(status), areas, project, pageable);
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
        checkProject(note, update.projectId());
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

    /** A project the note has already is always fine; a new one must be active and of the area of the note. */
    private void checkProject(Note note, UUID projectId) {
        if (projectId == null || projectId.equals(note.projectId())) {
            return;
        }
        projectProjectionRepository.findByProjectId(projectId)
                .filter(project -> project.area() == note.area() && project.status() == ProjectStatus.ACTIVE)
                .orElseThrow(() -> new ProjectNotAllowedException(projectId));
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
