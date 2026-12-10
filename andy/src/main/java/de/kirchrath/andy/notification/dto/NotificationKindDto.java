package de.kirchrath.andy.notification.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum NotificationKindDto {
    SOURCE_RECONNECT,
    TARGET_RECONNECT
}
