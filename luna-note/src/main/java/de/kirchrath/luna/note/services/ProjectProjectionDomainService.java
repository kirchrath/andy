package de.kirchrath.luna.note.services;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.luna.note.converter.NoteConverter;
import de.kirchrath.luna.note.converter.ProjectProjectionConverter;
import de.kirchrath.luna.note.data.entity.ProjectStatus;
import de.kirchrath.luna.note.data.repository.NoteRepository;
import de.kirchrath.luna.note.data.repository.ProjectProjectionRepository;
import de.kirchrath.luna.note.dto.project.ProjectEventDto;
import lombok.extern.slf4j.Slf4j;

/**
 * Keeps the copy of the projects of luna-project. A rejected project is taken from the notes that had it; an
 * archived one stays, so that finished work keeps its project.
 */
@Slf4j
@Service
@Transactional
public class ProjectProjectionDomainService {

    private final ProjectProjectionRepository projectProjectionRepository;
    private final NoteRepository noteRepository;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final ProjectProjectionConverter projectProjectionConverter;
    private final NoteConverter noteConverter;
    private final ApplicationEventPublisher eventPublisher;

    public ProjectProjectionDomainService(
            ProjectProjectionRepository projectProjectionRepository,
            NoteRepository noteRepository,
            JdbcAggregateTemplate aggregateTemplate,
            ProjectProjectionConverter projectProjectionConverter,
            NoteConverter noteConverter,
            ApplicationEventPublisher eventPublisher) {
        this.projectProjectionRepository = projectProjectionRepository;
        this.noteRepository = noteRepository;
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
        noteRepository.findByProjectId(event.getId()).forEach(note -> {
            var saved = noteRepository.save(note.toBuilder().projectId(null).build());
            eventPublisher.publishEvent(new NoteChangedEvent(noteConverter.toEventDto(saved)));
        });
    }
}
