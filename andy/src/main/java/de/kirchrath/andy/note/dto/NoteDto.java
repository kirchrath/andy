package de.kirchrath.andy.note.dto;

import de.kirchrath.andy.note.api.NoteDataDto;
import de.kirchrath.andy.platform.api.AuditDto;
import io.swagger.v3.oas.annotations.media.Schema;

public record NoteDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) NoteDataDto data,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit) {
}
