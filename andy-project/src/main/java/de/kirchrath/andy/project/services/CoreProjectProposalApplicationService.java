package de.kirchrath.andy.project.services;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.project.dto.core.ProjectProposalEventDto;

@Service
public class CoreProjectProposalApplicationService {

    private final ProjectDomainService projectDomainService;

    public CoreProjectProposalApplicationService(ProjectDomainService projectDomainService) {
        this.projectDomainService = projectDomainService;
    }

    public void process(ProjectProposalEventDto event) {
        projectDomainService.createProposal(event);
    }
}
