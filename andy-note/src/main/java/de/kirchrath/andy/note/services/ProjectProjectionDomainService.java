package de.kirchrath.andy.note.services;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.note.converter.NoteConverter;
import de.kirchrath.andy.note.converter.ProjectProjectionConverter;
import de.kirchrath.andy.note.data.entity.ProjectStatus;
import de.kirchrath.andy.note.data.repository.NoteRepository;
import de.kirchrath.andy.note.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.note.dto.project.ProjectEventDto;
import lombok.extern.slf4j.Slf4j;

/**
 * Keeps the copy of the projects of andy-project. A rejected project is taken from the notes that had it; an
 * archived one stays, so that finished work keeps its project.
 */
@Slf4j
@Service
@Transactional
public class ProjectProjectionDomainService {

    private final ProjectProjectionRepository projectProjectionRepository;
    private final NoteRepository noteRepository;
    private final NoteTags noteTags;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final ProjectProjectionConverter projectProjectionConverter;
    private final NoteConverter noteConverter;
    private final ApplicationEventPublisher eventPublisher;

    public ProjectProjectionDomainService(
            ProjectProjectionRepository projectProjectionRepository,
            NoteRepository noteRepository,
            NoteTags noteTags,
            JdbcAggregateTemplate aggregateTemplate,
            ProjectProjectionConverter projectProjectionConverter,
            NoteConverter noteConverter,
            ApplicationEventPublisher eventPublisher) {
        this.projectProjectionRepository = projectProjectionRepository;
        this.noteRepository = noteRepository;
        this.noteTags = noteTags;
        this.aggregateTemplate = aggregateTemplate;
        this.projectProjectionConverter = projectProjectionConverter;
        this.noteConverter = noteConverter;
        this.eventPublisher = eventPublisher;
    }

    public void process(ProjectEventDto event) {
        var projection = projectProjectionRepository.findByProjectId(event.getId());
        if (projection.isEmpty()) {
            // The projection has no optimistic lock, so Spring Data cannot tell a new one from an existing one.
            aggregateTemplate.insert(projectProjectionConverter.fromEvent(event));
        } else if (projection.get().version() < event.getAudit().getVersion()) {
            projectProjectionRepository.save(projectProjectionConverter.applyEvent(projection.get(), event));
        } else {
            log.debug("Ignored project {} in version {}; version {} was processed already",
                    event.getId(), event.getAudit().getVersion(), projection.get().version());
            return;
        }
        if (projectProjectionConverter.fromEvent(event).status() == ProjectStatus.REJECTED) {
            removeFromNotes(event);
        }
    }

    private void removeFromNotes(ProjectEventDto event) {
        noteTags.load(noteRepository.findByProjectId(event.getId())).forEach(note -> {
            var saved = noteRepository.save(note.toBuilder().projectId(null).build()).toBuilder().tags(note.tags()).build();
            eventPublisher.publishEvent(new NoteChangedEvent(noteConverter.toEventDto(saved)));
        });
    }
}
