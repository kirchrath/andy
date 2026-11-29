package de.kirchrath.andy.project.services;

import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.project.converter.ProjectConverter;
import de.kirchrath.andy.project.data.entity.Project;
import de.kirchrath.andy.project.data.entity.ProjectStatus;
import de.kirchrath.andy.project.data.repository.ProjectRepository;
import de.kirchrath.andy.project.dto.LifeAreaDto;
import de.kirchrath.andy.project.dto.core.ProjectProposalEventDto;
import de.kirchrath.andy.project.dto.ProjectCreateDto;
import de.kirchrath.andy.project.dto.ProjectDto;
import de.kirchrath.andy.project.dto.ProjectListDto;
import de.kirchrath.andy.project.dto.ProjectStatusDto;
import de.kirchrath.andy.project.dto.ProjectUpdateDto;
import de.kirchrath.andy.project.dto.ResourceReferenceDto;
import de.kirchrath.andy.project.exception.ProjectNameConflictException;
import de.kirchrath.andy.project.exception.ProjectNotFoundException;
import de.kirchrath.andy.project.exception.ProjectTransitionException;
import de.kirchrath.andy.project.exception.ProjectVersionConflictException;

@Service
@Transactional
public class ProjectDomainService {

    /** Newest first. */
    private static final Sort LIST_ORDER = Sort.by(Sort.Order.desc(Project::createdDate));

    private final ProjectRepository projectRepository;
    private final ProjectConverter projectConverter;
    private final ApplicationEventPublisher eventPublisher;

    public ProjectDomainService(
            ProjectRepository projectRepository,
            ProjectConverter projectConverter,
            ApplicationEventPublisher eventPublisher) {
        this.projectRepository = projectRepository;
        this.projectConverter = projectConverter;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public ProjectListDto listProjects(ProjectStatusDto status, List<LifeAreaDto> areas, Pageable pageable) {
        var pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), LIST_ORDER);
        var lifeAreas = projectConverter.toAreas(areas);
        var projects = status == null
                ? projectRepository.findByAreaIn(lifeAreas, pageRequest)
                : projectRepository.findByStatusAndAreaIn(projectConverter.toEntity(status), lifeAreas, pageRequest);
        return new ProjectListDto(
                projects.map(projectConverter::toListItemDto).getContent(),
                projects.getTotalPages(),
                projects.getTotalElements());
    }

    @Transactional(readOnly = true)
    public ProjectDto getProject(UUID id) {
        return projectConverter.toDto(findProject(id));
    }

    public ResourceReferenceDto createProject(ProjectCreateDto create) {
        var project = projectConverter.fromCreate(create);
        if (projectRepository.existsByAreaAndNameKeyAndStatusNot(
                project.area(), project.nameKey(), ProjectStatus.REJECTED)) {
            throw new ProjectNameConflictException(project.name());
        }
        return new ResourceReferenceDto(saveAndPublish(project).id());
    }

    /**
     * Stores a proposal of andy-core under the id it already gave to the elements. A proposal that arrives again is
     * ignored; one with the name of an existing project is stored as rejected, so that the elements drop it.
     */
    public void createProposal(ProjectProposalEventDto proposal) {
        if (projectRepository.existsById(proposal.getId())) {
            return;
        }
        var project = projectConverter.fromProposal(proposal);
        if (projectRepository.existsByAreaAndNameKeyAndStatusNot(
                project.area(), project.nameKey(), ProjectStatus.REJECTED)) {
            project = project.toBuilder().status(ProjectStatus.REJECTED).build();
        }
        saveAndPublish(project);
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
        if (projectRepository.existsByAreaAndNameKeyAndStatusNotAndIdNot(
                changed.area(), changed.nameKey(), ProjectStatus.REJECTED, id)) {
            throw new ProjectNameConflictException(changed.name());
        }
        return projectConverter.toDto(saveAndPublish(changed));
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
        return projectConverter.toDto(saveAndPublish(project.toBuilder().status(to).build()));
    }

    private Project findProject(UUID id) {
        return projectRepository.findById(id).orElseThrow(() -> new ProjectNotFoundException(id));
    }

    private Project saveAndPublish(Project project) {
        var saved = projectRepository.save(project);
        eventPublisher.publishEvent(new ProjectChangedEvent(projectConverter.toEventDto(saved)));
        return saved;
    }
}
