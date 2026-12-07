package de.kirchrath.andy.project.inbound;

import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.ProjectLookup;
import de.kirchrath.andy.project.services.ProjectApplicationService;
import java.util.List;
import de.kirchrath.andy.platform.api.ProjectOptionDto;

@Component
public class ProjectLookupProvider implements ProjectLookup {

    private final ProjectApplicationService applicationService;

    public ProjectLookupProvider(ProjectApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @Override
    public List<ProjectOptionDto> options() {
        return applicationService.options();
    }

    @Override
    public boolean isActive(UUID id) {
        return applicationService.isActive(id);
    }
}
