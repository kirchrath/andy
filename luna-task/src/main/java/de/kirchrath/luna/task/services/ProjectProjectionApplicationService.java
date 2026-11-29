package de.kirchrath.luna.task.services;

import org.springframework.stereotype.Service;

import de.kirchrath.luna.task.dto.project.ProjectEventDto;

@Service
public class ProjectProjectionApplicationService {

    private final ProjectProjectionDomainService projectProjectionDomainService;

    public ProjectProjectionApplicationService(ProjectProjectionDomainService projectProjectionDomainService) {
        this.projectProjectionDomainService = projectProjectionDomainService;
    }

    public void process(ProjectEventDto event) {
        projectProjectionDomainService.process(event);
    }
}
