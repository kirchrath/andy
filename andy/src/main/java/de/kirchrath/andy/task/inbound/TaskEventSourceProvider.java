package de.kirchrath.andy.task.inbound;

import java.util.List;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.task.api.TaskEventDto;
import de.kirchrath.andy.task.api.TaskEventSource;
import de.kirchrath.andy.task.services.TaskApplicationService;

@Component
public class TaskEventSourceProvider implements TaskEventSource {

    private final TaskApplicationService applicationService;

    public TaskEventSourceProvider(TaskApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @Override
    public List<TaskEventDto> events() {
        return applicationService.events();
    }
}
