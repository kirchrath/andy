package de.kirchrath.andy.note.api;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import de.kirchrath.andy.platform.api.ElementOriginDto;
import io.swagger.v3.oas.annotations.media.Schema;

/** {@code sourceId}: the id of the input or of the entry in the source the note came from. */
public record NoteDataDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String summary,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) NoteStatusDto status,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime archivedDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) NoteSourceDto source,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID sourceId,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) ElementOriginDto origin,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String triggeredBy,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean edited,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID projectId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<String> tags) {
}
