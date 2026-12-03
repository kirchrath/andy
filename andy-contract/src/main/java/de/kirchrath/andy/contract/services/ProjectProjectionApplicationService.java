package de.kirchrath.andy.contract.services;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.contract.dto.project.ProjectEventDto;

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
