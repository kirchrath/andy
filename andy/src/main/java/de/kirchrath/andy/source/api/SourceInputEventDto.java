package de.kirchrath.andy.source.api;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * An entry a source read (an email); sent to the {@code analysis} module, which analyzes it like a manual input. {@code id}
 * is the id of the new input (so a delivery repeated by the event bus creates it only once), {@code externalId} the id the
 * source gave the entry (for emails UIDVALIDITY and UID), unique per source; {@code from} and {@code subject} are sender and
 * subject of an email, {@code text} what the analysis reads.
 */
public record SourceInputEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID sourceId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String externalId,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String from,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String subject,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String text,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String triggeredBy) {
}
