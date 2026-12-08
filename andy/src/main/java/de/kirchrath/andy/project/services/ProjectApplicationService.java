package de.kirchrath.andy.project.services;

import de.kirchrath.andy.project.api.ProjectEventDto;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import de.kirchrath.andy.platform.api.ResourceReferenceDto;
import de.kirchrath.andy.project.api.ProjectStatusDto;
import de.kirchrath.andy.project.dto.ProjectCreateDto;
import de.kirchrath.andy.project.dto.ProjectDto;
import de.kirchrath.andy.project.dto.ProjectListDto;
import de.kirchrath.andy.project.dto.ProjectUpdateDto;
import java.util.List;
import de.kirchrath.andy.platform.api.ProjectOptionDto;
import de.kirchrath.andy.analysis.api.AnalysisProjectEventDto;

@Service
public class ProjectApplicationService {

    private final ProjectDomainService domainService;

    public ProjectApplicationService(ProjectDomainService domainService) {
        this.domainService = domainService;
    }

    public ProjectListDto listProjects(ProjectStatusDto status, Pageable pageable) {
        return domainService.listProjects(status, pageable);
    }

    public ProjectDto getProject(UUID id) {
        return domainService.getProject(id);
    }

    public ResourceReferenceDto createProject(ProjectCreateDto create) {
        return domainService.createProject(create);
    }

    public ProjectDto updateProject(UUID id, ProjectUpdateDto update) {
        return domainService.updateProject(id, update);
    }

    public List<ProjectOptionDto> options() {
        return domainService.options();
    }

    public void createProposal(AnalysisProjectEventDto event) {
        domainService.createProposal(event);
    }

    public boolean isActive(UUID id) {
        return domainService.isActive(id);
    }

    public ProjectDto archiveProject(UUID id) {
        return domainService.archiveProject(id);
    }

    public ProjectDto reactivateProject(UUID id) {
        return domainService.reactivateProject(id);
    }

    public ProjectDto confirmProject(UUID id) {
        return domainService.confirmProject(id);
    }

    public ProjectDto rejectProject(UUID id) {
        return domainService.rejectProject(id);
    }

    public List<ProjectEventDto> events() {
        return domainService.events();
    }
}
