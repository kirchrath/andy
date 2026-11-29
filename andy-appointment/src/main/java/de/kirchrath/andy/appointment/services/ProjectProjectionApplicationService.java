package de.kirchrath.andy.appointment.services;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.appointment.dto.project.ProjectEventDto;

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
