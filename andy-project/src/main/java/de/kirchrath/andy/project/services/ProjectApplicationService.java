package de.kirchrath.andy.project.services;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import de.kirchrath.andy.project.dto.LifeAreaDto;
import de.kirchrath.andy.project.dto.ProjectCreateDto;
import de.kirchrath.andy.project.dto.ProjectDto;
import de.kirchrath.andy.project.dto.ProjectListDto;
import de.kirchrath.andy.project.dto.ProjectStatusDto;
import de.kirchrath.andy.project.dto.ProjectUpdateDto;
import de.kirchrath.andy.project.dto.ResourceReferenceDto;

@Service
public class ProjectApplicationService {

    private final ProjectDomainService projectDomainService;

    public ProjectApplicationService(ProjectDomainService projectDomainService) {
        this.projectDomainService = projectDomainService;
    }

    public ProjectListDto listProjects(ProjectStatusDto status, List<LifeAreaDto> areas, Pageable pageable) {
        return projectDomainService.listProjects(status, areas, pageable);
    }

    public ProjectDto getProject(UUID id) {
        return projectDomainService.getProject(id);
    }

    public ResourceReferenceDto createProject(ProjectCreateDto create) {
        return projectDomainService.createProject(create);
    }

    public ProjectDto updateProject(UUID id, ProjectUpdateDto update) {
        return projectDomainService.updateProject(id, update);
    }

    public ProjectDto archiveProject(UUID id) {
        return projectDomainService.archiveProject(id);
    }

    public ProjectDto reactivateProject(UUID id) {
        return projectDomainService.reactivateProject(id);
    }

    public ProjectDto confirmProject(UUID id) {
        return projectDomainService.confirmProject(id);
    }

    public ProjectDto rejectProject(UUID id) {
        return projectDomainService.rejectProject(id);
    }
}
