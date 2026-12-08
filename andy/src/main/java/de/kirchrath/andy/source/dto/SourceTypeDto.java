package de.kirchrath.andy.source.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum SourceTypeDto {
    MAIL_IMAP,
    CALENDAR_CALDAV
}
