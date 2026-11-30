package de.kirchrath.andy.mail.converter;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.mail.data.entity.MailAccountSetting;
import de.kirchrath.andy.mail.data.entity.MailDirectorySetting;
import de.kirchrath.andy.mail.dto.MailAccountSettingDataDto;
import de.kirchrath.andy.mail.dto.MailAccountSettingListItemDto;
import de.kirchrath.andy.mail.dto.MailDirectorySettingDataDto;
import de.kirchrath.andy.mail.dto.MailDirectorySettingListItemDto;

@Component
public class MailSettingConverter {

    private final MailSettingMapper mailSettingMapper;

    public MailSettingConverter(MailSettingMapper mailSettingMapper) {
        this.mailSettingMapper = mailSettingMapper;
    }

    public MailAccountSettingListItemDto toListItem(MailAccountSetting setting, boolean passwordSet) {
        return new MailAccountSettingListItemDto(
                setting.name(),
                new MailAccountSettingDataDto(
                        setting.username(),
                        setting.host(),
                        setting.port(),
                        setting.folder(),
                        mailSettingMapper.toDto(setting.area())),
                passwordSet);
    }

    public MailDirectorySettingListItemDto toListItem(MailDirectorySetting setting) {
        return new MailDirectorySettingListItemDto(
                setting.name(),
                new MailDirectorySettingDataDto(setting.path(), mailSettingMapper.toDto(setting.area())));
    }

    public MailAccountSetting toEntity(String name, MailAccountSettingDataDto data) {
        return MailAccountSetting.builder()
                .name(name)
                .username(data.username())
                .host(data.host())
                .port(data.port())
                .folder(data.folder())
                .area(mailSettingMapper.toEntity(data.area()))
                .build();
    }

    public MailDirectorySetting toEntity(String name, MailDirectorySettingDataDto data) {
        return MailDirectorySetting.builder()
                .name(name)
                .path(data.path())
                .area(mailSettingMapper.toEntity(data.area()))
                .build();
    }
}
