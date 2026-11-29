package de.kirchrath.luna.note.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum NoteStatusDto {
    ACTIVE, ARCHIVED
}
