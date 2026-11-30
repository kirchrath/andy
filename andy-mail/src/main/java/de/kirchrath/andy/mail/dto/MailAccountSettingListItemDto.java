package de.kirchrath.andy.mail.dto;

/**
 * @param name        the name of the account
 * @param data        its settings
 * @param passwordSet whether the password was handed over since the start (it is kept by the shell, not shown)
 */
public record MailAccountSettingListItemDto(String name, MailAccountSettingDataDto data, boolean passwordSet) {
}
