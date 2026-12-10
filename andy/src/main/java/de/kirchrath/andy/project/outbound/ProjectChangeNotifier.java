package de.kirchrath.andy.project.outbound;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.project.config.ProjectPushProperties;
import de.kirchrath.andy.project.dto.ProjectChangedDto;
import de.kirchrath.andy.project.services.ProjectChangedEvent;

/** Sends a signal to the members of the tenant once the change of a project is committed. */
@Component
public class ProjectChangeNotifier {

    private final Push push;
    private final ProjectPushProperties paths;

    public ProjectChangeNotifier(Push push, ProjectPushProperties paths) {
        this.push = push;
        this.paths = paths;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void notifyChanged(ProjectChangedEvent event) {
        push.toTenant(paths.projects(), new ProjectChangedDto(event.project().id()));
    }
}
