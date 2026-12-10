package de.kirchrath.andy.source.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum SourceTypeDto {
    MAIL_IMAP,
    MAIL_GMAIL,
    MAIL_MICROSOFT,
    CALENDAR_CALDAV,
    CALENDAR_GOOGLE,
    CALENDAR_MICROSOFT,
    MARKDOWN_GIT
}
