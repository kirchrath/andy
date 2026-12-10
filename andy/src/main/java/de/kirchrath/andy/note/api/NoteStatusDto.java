package de.kirchrath.andy.note.api;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum NoteStatusDto {
    ACTIVE,
    ARCHIVED
}
