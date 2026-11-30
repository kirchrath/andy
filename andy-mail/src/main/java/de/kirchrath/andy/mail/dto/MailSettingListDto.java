package de.kirchrath.andy.mail.dto;

import java.util.List;

/** The email settings of the local edition: IMAP accounts and watched directories. */
public record MailSettingListDto(
        List<MailAccountSettingListItemDto> accounts, List<MailDirectorySettingListItemDto> directories) {
}
