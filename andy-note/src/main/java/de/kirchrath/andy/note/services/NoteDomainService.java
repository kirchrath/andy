package de.kirchrath.andy.note.services;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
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
    private final NoteTags noteTags;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final NoteConverter noteConverter;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;

    public NoteDomainService(
            NoteRepository noteRepository,
            ProjectProjectionRepository projectProjectionRepository,
            NoteTags noteTags,
            JdbcAggregateTemplate aggregateTemplate,
            NoteConverter noteConverter,
            TimeProvider timeProvider,
            ApplicationEventPublisher eventPublisher) {
        this.noteRepository = noteRepository;
        this.projectProjectionRepository = projectProjectionRepository;
        this.noteTags = noteTags;
        this.aggregateTemplate = aggregateTemplate;
        this.noteConverter = noteConverter;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public NoteListDto listNotes(
            NoteStatusDto status, List<LifeAreaDto> areas, UUID project, String tag, Pageable pageable) {
        var criteria = Criteria.where("area").in(noteConverter.toAreas(areas));
        if (status != null) {
            criteria = criteria.and("status").is(noteConverter.toEntity(status));
        }
        if (project != null) {
            criteria = criteria.and("projectId").is(project);
        }
        if (tag != null) {
            var ids = noteTags.idsOf(tag);
            if (ids.isEmpty()) {
                return new NoteListDto(List.of(), 0, 0);
            }
            criteria = criteria.and("id").in(ids);
        }
        var notes = aggregateTemplate.findAll(
                Query.query(criteria).sort(LIST_ORDER), Note.class,
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));
        var items = noteTags.load(notes.getContent()).stream().map(noteConverter::toListItemDto).toList();
        return new NoteListDto(items, notes.getTotalPages(), notes.getTotalElements());
    }

    /** The tags of the notes of the given areas, sorted, as suggestions for the tags of a note. */
    @Transactional(readOnly = true)
    public List<String> listTags(List<LifeAreaDto> areas) {
        var notes = noteRepository.findByAreaIn(noteConverter.toAreas(areas), Pageable.unpaged());
        return noteTags.tagsOf(notes.map(Note::id).getContent());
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
        return save(noteConverter.applyUpdate(note, update), update.tags());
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
        return noteTags.load(noteRepository.findById(id).orElseThrow(() -> new NoteNotFoundException(id)));
    }

    private NoteDto save(Note note) {
        return save(note, note.tags());
    }

    private NoteDto save(Note note, List<String> tags) {
        var saved = noteTags.replace(noteRepository.save(note), tags);
        eventPublisher.publishEvent(new NoteChangedEvent(noteConverter.toEventDto(saved)));
        return noteConverter.toDto(saved);
    }
}
