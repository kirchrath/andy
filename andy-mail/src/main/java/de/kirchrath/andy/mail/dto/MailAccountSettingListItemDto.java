package de.kirchrath.andy.mail.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * @param name        the name of the account
 * @param data        its settings
 * @param passwordSet whether the password was handed over since the start (it is kept by the shell, not shown)
 */
public record MailAccountSettingListItemDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) MailAccountSettingDataDto data,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean passwordSet) {
}
