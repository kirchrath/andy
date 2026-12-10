package de.kirchrath.andy.notification.services;

/** Raised inside the transaction after notifications were added or removed; the clients are told after the commit. */
public record NotificationChangedEvent() {
}
