package de.kirchrath.andy.mail.services;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import de.kirchrath.andy.mail.dto.MailAccountSettingDataDto;
import de.kirchrath.andy.mail.dto.MailDirectorySettingDataDto;
import de.kirchrath.andy.mail.dto.MailSettingListDto;
import de.kirchrath.andy.mail.dto.MailTestResultDto;

@Service
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
public class MailSettingApplicationService {

    private final MailSettingDomainService mailSettingDomainService;

    public MailSettingApplicationService(MailSettingDomainService mailSettingDomainService) {
        this.mailSettingDomainService = mailSettingDomainService;
    }

    public MailSettingListDto findMailSettings() {
        return mailSettingDomainService.findMailSettings();
    }

    public void saveAccount(String name, MailAccountSettingDataDto data) {
        mailSettingDomainService.saveAccount(name, data);
    }

    public void deleteAccount(String name) {
        mailSettingDomainService.deleteAccount(name);
    }

    public void saveDirectory(String name, MailDirectorySettingDataDto data) {
        mailSettingDomainService.saveDirectory(name, data);
    }

    public void deleteDirectory(String name) {
        mailSettingDomainService.deleteDirectory(name);
    }

    public MailTestResultDto testAccount(String name) {
        return mailSettingDomainService.testAccount(name);
    }
}
