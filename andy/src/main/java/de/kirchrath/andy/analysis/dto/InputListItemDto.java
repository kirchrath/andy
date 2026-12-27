package de.kirchrath.andy.analysis.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** {@code createdBy}: the {@code sub} of the member who gave the input; {@code failure}: why the last analysis failed; {@code waitingForAi}: the AI provider cannot be reached, the input waits for it; {@code aiAddressUnknown}: it waits because the address of the provider is unknown; {@code elements}: what the analysis found in it. */
public record InputListItemDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String text,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) InputStatusDto status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) OffsetDateTime createdDate,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String failure,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean waitingForAi,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean aiAddressUnknown,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String createdBy,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<InputElementDto> elements) {
}
