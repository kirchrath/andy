package de.kirchrath.andy.mail.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/** The email settings of the local edition: IMAP accounts and watched directories. */
public record MailSettingListDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<MailAccountSettingListItemDto> accounts,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<MailDirectorySettingListItemDto> directories) {
}
