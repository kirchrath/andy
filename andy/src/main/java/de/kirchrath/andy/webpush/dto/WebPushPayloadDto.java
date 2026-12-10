package de.kirchrath.andy.webpush.dto;

import de.kirchrath.andy.platform.api.NotificationKind;

/** The message a browser gets: the service worker makes the text of the notification from the kind (it knows the language). */
public record WebPushPayloadDto(NotificationKind kind, String text) {
}
