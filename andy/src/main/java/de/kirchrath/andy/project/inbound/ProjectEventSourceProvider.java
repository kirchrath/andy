package de.kirchrath.andy.project.inbound;

import java.util.List;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.project.api.ProjectEventDto;
import de.kirchrath.andy.project.api.ProjectEventSource;
import de.kirchrath.andy.project.services.ProjectApplicationService;

@Component
public class ProjectEventSourceProvider implements ProjectEventSource {

    private final ProjectApplicationService applicationService;

    public ProjectEventSourceProvider(ProjectApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @Override
    public List<ProjectEventDto> events() {
        return applicationService.events();
    }
}
