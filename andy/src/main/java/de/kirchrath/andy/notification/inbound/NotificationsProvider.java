package de.kirchrath.andy.notification.inbound;

import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.notification.services.NotificationApplicationService;
import de.kirchrath.andy.platform.api.NotificationKind;
import de.kirchrath.andy.platform.api.Notifications;

/** Lets the other modules raise and resolve notifications without depending on this module. */
@Component
public class NotificationsProvider implements Notifications {

    private final NotificationApplicationService applicationService;

    public NotificationsProvider(NotificationApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @Override
    public void raise(String recipient, NotificationKind kind, UUID subjectId, String text) {
        applicationService.raise(recipient, kind, subjectId, text);
    }

    @Override
    public void resolve(NotificationKind kind, UUID subjectId) {
        applicationService.resolve(kind, subjectId);
    }
}
