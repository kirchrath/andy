package de.kirchrath.andy.notification.outbound;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.notification.config.NotificationPushProperties;
import de.kirchrath.andy.notification.dto.NotificationChangedDto;
import de.kirchrath.andy.notification.services.NotificationChangedEvent;
import de.kirchrath.andy.platform.api.Push;

/** Sends a signal to the members of the tenant once a change of the notifications is committed. */
@Component
public class NotificationChangeNotifier {

    private final Push push;
    private final NotificationPushProperties paths;

    public NotificationChangeNotifier(Push push, NotificationPushProperties paths) {
        this.push = push;
        this.paths = paths;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void notifyChanged(NotificationChangedEvent event) {
        push.toTenant(paths.notifications(), new NotificationChangedDto());
    }
}
