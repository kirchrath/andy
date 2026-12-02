package de.kirchrath.andy.mail.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * @param imported     how many emails were taken over
 * @param alreadyKnown how many were taken over before (the same Message-Id or the same content)
 * @param failed       the names of the files that could not be read
 */
public record MailImportResultDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int imported,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int alreadyKnown,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<String> failed) {
}
