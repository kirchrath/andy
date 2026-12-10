package de.kirchrath.andy.note.services;

import de.kirchrath.andy.note.api.NoteEventDto;
import java.util.List;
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
import de.kirchrath.andy.platform.api.ProjectLookup;
import de.kirchrath.andy.platform.api.ProjectUnavailableException;
import java.util.ArrayList;

/** The notes of the tenant of the context. */
@Service
@Transactional
public class NoteDomainService {

    /** The newest first. */
    private static final Sort LIST_ORDER = Sort.by(Sort.Order.desc("createdDate"), Sort.Order.asc("id"));

    private final NoteRepository noteRepository;
    private final NoteTags noteTags;
    private final ProjectLookup projectLookup;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final NoteConverter noteConverter;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;

    public NoteDomainService(NoteRepository noteRepository, NoteTags noteTags, ProjectLookup projectLookup, JdbcAggregateTemplate aggregateTemplate,
            NoteConverter noteConverter, TimeProvider timeProvider, ApplicationEventPublisher eventPublisher) {
        this.noteRepository = noteRepository;
        this.noteTags = noteTags;
        this.projectLookup = projectLookup;
        this.aggregateTemplate = aggregateTemplate;
        this.noteConverter = noteConverter;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
    }

    /** Creates the note the analysis found; an event delivered again (same note id) changes nothing. */
    public void createFromAnalysis(AnalysisNoteEventDto event) {
        if (noteRepository.existsById(event.id())) {
            return;
        }
        save(noteConverter.toNewNote(event), event.tags());
    }

    @Transactional(readOnly = true)
    public NoteListDto listNotes(NoteStatusDto status, String tag, UUID project, Pageable pageable) {
        var pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), LIST_ORDER);
        Page<Note> notes;
        if (tag == null && project == null) {
            notes = status == null
                    ? noteRepository.findAll(pageRequest)
                    : noteRepository.findByStatus(noteConverter.toEntity(status), pageRequest);
        } else {
            var conditions = new ArrayList<Criteria>();
            if (tag != null) {
                var ids = noteTags.idsOf(tag);
                if (ids.isEmpty()) {
                    return new NoteListDto(List.of(), 0, 0);
                }
                conditions.add(Criteria.where("id").in(ids));
            }
            if (project != null) {
                conditions.add(Criteria.where("projectId").is(project));
            }
            if (status != null) {
                conditions.add(Criteria.where("status").is(noteConverter.toEntity(status)));
            }
            notes = aggregateTemplate.findAll(Query.query(Criteria.from(conditions)), Note.class, pageRequest);
        }
        var items = noteTags.load(notes.getContent()).stream().map(noteConverter::toListItemDto).toList();
        return new NoteListDto(items, notes.getTotalPages(), notes.getTotalElements());
    }

    /** The tags of all notes, sorted, as suggestions for the tags of a note. */
    @Transactional(readOnly = true)
    public List<String> listTags() {
        return noteTags.all();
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
        checkProject(note.projectId(), update.projectId());
        return save(noteConverter.applyUpdate(note, update), update.tags());
    }

    /** The project was rejected: the notes that were not edited lose it. */
    public void removeRejectedProject(UUID projectId) {
        noteTags.load(noteRepository.findByProjectIdAndEditedFalse(projectId))
                .forEach(note -> save(note.toBuilder().projectId(null).build()));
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

    private void checkProject(UUID current, UUID wanted) {
        if (wanted != null && !wanted.equals(current) && !projectLookup.isActive(wanted)) {
            throw new ProjectUnavailableException(wanted);
        }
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

    /** All notes as events, for the graph to be built anew. */
    @Transactional(readOnly = true)
    public List<NoteEventDto> events() {
        return noteTags.load(noteRepository.findAll()).stream().map(noteConverter::toEventDto).toList();
    }
}
