package de.kirchrath.andy.note.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** Signal to the clients that a note was created or changed; they load it via REST. */
public record NoteChangedDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id) {
}
