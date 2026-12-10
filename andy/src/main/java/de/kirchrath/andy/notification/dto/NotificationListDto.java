package de.kirchrath.andy.notification.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

public record NotificationListDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<NotificationDto> items) {
}
