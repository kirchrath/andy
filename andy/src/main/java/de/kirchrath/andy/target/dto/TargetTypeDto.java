package de.kirchrath.andy.target.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum TargetTypeDto {
    CALDAV,
    GOOGLE_CALENDAR,
    GOOGLE_TASKS,
    MARKDOWN_GIT
}
