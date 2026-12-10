package de.kirchrath.andy.task.outbound;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.task.config.TaskPushProperties;
import de.kirchrath.andy.task.dto.TaskChangedDto;
import de.kirchrath.andy.task.services.TaskChangedEvent;

/** Sends a signal to the members of the tenant once the change of a task is committed. */
@Component
public class TaskChangeNotifier {

    private final Push push;
    private final TaskPushProperties paths;

    public TaskChangeNotifier(Push push, TaskPushProperties paths) {
        this.push = push;
        this.paths = paths;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void notifyChanged(TaskChangedEvent event) {
        push.toTenant(paths.tasks(), new TaskChangedDto(event.task().id()));
    }
}
