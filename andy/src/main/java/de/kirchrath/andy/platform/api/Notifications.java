package de.kirchrath.andy.platform.api;

import java.util.UUID;

/**
 * Personal notifications of the tenant of the context, for modules that notice a problem the member has to fix. Implemented
 * by the {@code notification} module (here, so that no module depends on it).
 */
public interface Notifications {

    /** Notifies the recipient (the {@code sub}); nothing happens if the same notification is open already. */
    void raise(String recipient, NotificationKind kind, UUID subjectId, String text);

    /** The cause is fixed: removes the notification of the subject (of every recipient). */
    void resolve(NotificationKind kind, UUID subjectId);
}
