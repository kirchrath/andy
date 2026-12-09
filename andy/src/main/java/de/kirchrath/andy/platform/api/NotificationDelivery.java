package de.kirchrath.andy.platform.api;

/**
 * Takes a new notification of the tenant of the context to the member by other means than the open page (e.g. Web Push).
 * Called after the notification is committed; implemented by modules that deliver, so that the notification module needs none.
 */
public interface NotificationDelivery {

    void deliver(String recipient, NotificationKind kind, String text);
}
