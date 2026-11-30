package de.kirchrath.andy.note.services;

import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.note.converter.NoteConverter;
import de.kirchrath.andy.note.data.entity.CoreNoteProjection;
import de.kirchrath.andy.note.data.entity.Note;
import de.kirchrath.andy.note.data.entity.NoteSource;
import de.kirchrath.andy.note.data.entity.ProjectStatus;
import de.kirchrath.andy.note.data.repository.CoreNoteProjectionRepository;
import de.kirchrath.andy.note.data.repository.NoteRepository;
import de.kirchrath.andy.note.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.note.dto.core.NoteEventDto;
import lombok.extern.slf4j.Slf4j;

/** Processes note events of andy-core: only newer versions pass the projection and create or update the note. */
@Slf4j
@Service
@Transactional
public class CoreNoteDomainService {

    private final CoreNoteProjectionRepository projectionRepository;
    private final ProjectProjectionRepository projectProjectionRepository;
    private final NoteRepository noteRepository;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final NoteTags noteTags;
    private final NoteConverter noteConverter;
    private final ApplicationEventPublisher eventPublisher;

    public CoreNoteDomainService(
            CoreNoteProjectionRepository projectionRepository,
            ProjectProjectionRepository projectProjectionRepository,
            NoteRepository noteRepository,
            JdbcAggregateTemplate aggregateTemplate,
            NoteTags noteTags,
            NoteConverter noteConverter,
            ApplicationEventPublisher eventPublisher) {
        this.projectionRepository = projectionRepository;
        this.projectProjectionRepository = projectProjectionRepository;
        this.noteRepository = noteRepository;
        this.aggregateTemplate = aggregateTemplate;
        this.noteTags = noteTags;
        this.noteConverter = noteConverter;
        this.eventPublisher = eventPublisher;
    }

    public void process(NoteEventDto event) {
        var coreVersion = event.getAudit().getVersion();
        var projection = projectionRepository.findByCoreNoteId(event.getId());
        if (projection.isEmpty()) {
            // The projection has no optimistic lock, so Spring Data cannot tell a new one from an existing one.
            aggregateTemplate.insert(new CoreNoteProjection(null, event.getId(), coreVersion));
            publish(noteTags.replace(
                    noteRepository.save(noteConverter.fromCore(event, usableProject(event))), event.getData().getTags()));
            return;
        }
        if (projection.get().version() >= coreVersion) {
            log.debug("Ignored core note {} in version {}; version {} was processed already",
                    event.getId(), coreVersion, projection.get().version());
            return;
        }
        projectionRepository.save(projection.get().withVersion(coreVersion));
        var note = noteTags.load(noteRepository.findBySourceAndSourceId(NoteSource.CORE, event.getId()).orElseThrow());
        if (note.edited()) {
            log.debug("Kept edited note {}; core note {} version {} is not applied", note.id(), event.getId(),
                    coreVersion);
            return;
        }
        publish(noteTags.replace(
                noteRepository.save(noteConverter.applyCore(note, event, usableProject(event))), event.getData().getTags()));
    }

    /** A project that was rejected already (its event can overtake the one of the note) is not assigned. */
    private UUID usableProject(NoteEventDto event) {
        var projectId = event.getProjectId();
        if (projectId == null) {
            return null;
        }
        return projectProjectionRepository.findByProjectId(projectId)
                .filter(project -> project.status() == ProjectStatus.REJECTED)
                .isPresent() ? null : projectId;
    }

    private void publish(Note note) {
        eventPublisher.publishEvent(new NoteChangedEvent(noteConverter.toEventDto(note)));
    }
}
