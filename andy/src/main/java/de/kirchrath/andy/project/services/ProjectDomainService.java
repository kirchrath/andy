package de.kirchrath.andy.project.services;

import de.kirchrath.andy.project.api.ProjectEventDto;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.platform.api.ResourceReferenceDto;
import de.kirchrath.andy.project.api.ProjectStatusDto;
import de.kirchrath.andy.project.converter.ProjectConverter;
import de.kirchrath.andy.project.data.entity.Project;
import de.kirchrath.andy.project.data.entity.ProjectStatus;
import de.kirchrath.andy.project.data.repository.ProjectRepository;
import de.kirchrath.andy.project.dto.ProjectCreateDto;
import de.kirchrath.andy.project.dto.ProjectDto;
import de.kirchrath.andy.project.dto.ProjectListDto;
import de.kirchrath.andy.project.dto.ProjectUpdateDto;
import de.kirchrath.andy.project.exception.ProjectNameConflictException;
import de.kirchrath.andy.project.exception.ProjectNotFoundException;
import de.kirchrath.andy.project.exception.ProjectTransitionException;
import de.kirchrath.andy.project.exception.ProjectVersionConflictException;
import java.util.List;
import de.kirchrath.andy.platform.api.ProjectOptionDto;
import de.kirchrath.andy.analysis.api.AnalysisProjectEventDto;

/** The projects of the tenant of the context. They are never deleted. */
@Service
@Transactional
public class ProjectDomainService {

    /** The newest first. */
    private static final Sort LIST_ORDER = Sort.by(Sort.Order.desc("createdDate"), Sort.Order.asc("id"));

    private static final Sort OPTION_ORDER = Sort.by(Sort.Order.asc("nameKey"), Sort.Order.asc("id"));

    private final ProjectRepository projectRepository;
    private final ProjectConverter projectConverter;
    private final ApplicationEventPublisher eventPublisher;

    public ProjectDomainService(ProjectRepository projectRepository, ProjectConverter projectConverter,
            ApplicationEventPublisher eventPublisher) {
        this.projectRepository = projectRepository;
        this.projectConverter = projectConverter;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public ProjectListDto listProjects(ProjectStatusDto status, Pageable pageable) {
        var pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), LIST_ORDER);
        var projects = status == null
                ? projectRepository.findAll(pageRequest)
                : projectRepository.findByStatus(projectConverter.toEntity(status), pageRequest);
        var items = projects.getContent().stream().map(projectConverter::toListItemDto).toList();
        return new ProjectListDto(items, projects.getTotalPages(), projects.getTotalElements());
    }

    @Transactional(readOnly = true)
    public ProjectDto getProject(UUID id) {
        return projectConverter.toDto(findProject(id));
    }

    public ResourceReferenceDto createProject(ProjectCreateDto create) {
        var project = projectConverter.fromCreate(create);
        if (projectRepository.existsByNameKeyAndStatusNot(project.nameKey(), ProjectStatus.REJECTED)) {
            throw new ProjectNameConflictException(project.name());
        }
        return new ResourceReferenceDto(save(project).id());
    }

    /** Renaming and describing is possible while the project is proposed or active. */
    public ProjectDto updateProject(UUID id, ProjectUpdateDto update) {
        var project = findProject(id);
        if (!project.version().equals(update.version())) {
            throw new ProjectVersionConflictException(id, update.version(), project.version());
        }
        if (project.status() == ProjectStatus.ARCHIVED || project.status() == ProjectStatus.REJECTED) {
            throw new ProjectTransitionException(id, project.status().name(), "edited");
        }
        var changed = projectConverter.applyUpdate(project, update);
        if (projectRepository.existsByNameKeyAndStatusNotAndIdNot(changed.nameKey(), ProjectStatus.REJECTED, id)) {
            throw new ProjectNameConflictException(changed.name());
        }
        return projectConverter.toDto(save(changed));
    }

    public ProjectDto archiveProject(UUID id) {
        return move(id, ProjectStatus.ACTIVE, ProjectStatus.ARCHIVED);
    }

    public ProjectDto reactivateProject(UUID id) {
        return move(id, ProjectStatus.ARCHIVED, ProjectStatus.ACTIVE);
    }

    public ProjectDto confirmProject(UUID id) {
        return move(id, ProjectStatus.PROPOSED, ProjectStatus.ACTIVE);
    }

    public ProjectDto rejectProject(UUID id) {
        return move(id, ProjectStatus.PROPOSED, ProjectStatus.REJECTED);
    }

    /** The same status again changes nothing; any other start status is a conflict. */
    private ProjectDto move(UUID id, ProjectStatus from, ProjectStatus to) {
        var project = findProject(id);
        if (project.status() == to) {
            return projectConverter.toDto(project);
        }
        if (project.status() != from) {
            throw new ProjectTransitionException(id, project.status().name(), to.name());
        }
        return projectConverter.toDto(save(project.toBuilder().status(to).build()));
    }

    @Transactional(readOnly = true)
    public List<ProjectOptionDto> options() {
        return projectRepository.findByStatusIn(List.of(ProjectStatus.ACTIVE, ProjectStatus.PROPOSED), OPTION_ORDER)
                .stream()
                .map(project -> new ProjectOptionDto(project.id(), project.name(), project.description()))
                .toList();
    }

    /**
     * Stores a project the analysis proposes under the id it already gave to the elements. A proposal delivered again is
     * ignored; one whose name is taken is stored as rejected, so that the elements drop it.
     */
    public void createProposal(AnalysisProjectEventDto event) {
        if (projectRepository.existsById(event.id())) {
            return;
        }
        var project = projectConverter.fromProposal(event);
        if (projectRepository.existsByNameKeyAndStatusNot(project.nameKey(), ProjectStatus.REJECTED)) {
            project = project.toBuilder().status(ProjectStatus.REJECTED).build();
        }
        save(project);
    }

    @Transactional(readOnly = true)
    public boolean isActive(UUID id) {
        return projectRepository.findById(id).filter(project -> project.status() == ProjectStatus.ACTIVE).isPresent();
    }

    private Project findProject(UUID id) {
        return projectRepository.findById(id).orElseThrow(() -> new ProjectNotFoundException(id));
    }

    private Project save(Project project) {
        var saved = projectRepository.save(project);
        eventPublisher.publishEvent(new ProjectChangedEvent(projectConverter.toEventDto(saved)));
        return saved;
    }

    /** All projects as events, for the graph to be built anew. */
    @Transactional(readOnly = true)
    public List<ProjectEventDto> events() {
        return projectRepository.findAll().stream().map(projectConverter::toEventDto).toList();
    }
}
