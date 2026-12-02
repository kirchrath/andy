package de.kirchrath.andy.mail.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** A watched directory by its name. */
public record MailDirectorySettingListItemDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name, @Schema(requiredMode = Schema.RequiredMode.REQUIRED) MailDirectorySettingDataDto data) {
}
