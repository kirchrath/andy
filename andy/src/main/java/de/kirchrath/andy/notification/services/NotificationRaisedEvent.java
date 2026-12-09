package de.kirchrath.andy.notification.services;

import de.kirchrath.andy.platform.api.NotificationKind;

/** Raised inside the transaction when a notification was added; it is delivered after the commit. */
public record NotificationRaisedEvent(String recipient, NotificationKind kind, String text) {
}
