package de.kirchrath.andy.mail.services;

import java.util.List;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.mail.dto.LifeAreaDto;
import de.kirchrath.andy.mail.dto.MailImportResultDto;
import de.kirchrath.andy.mail.dto.UploadedMailFileDto;

@Service
public class MailApplicationService {

    private final MailDomainService mailDomainService;

    public MailApplicationService(MailDomainService mailDomainService) {
        this.mailDomainService = mailDomainService;
    }

    public List<String> findAccountNames() {
        return mailDomainService.findAccountNames();
    }

    public void poll(String accountName) {
        mailDomainService.poll(accountName);
    }

    public List<String> findDirectoryNames() {
        return mailDomainService.findDirectoryNames();
    }

    public void pollDirectory(String name) {
        mailDomainService.pollDirectory(name);
    }

    public MailImportResultDto importFiles(List<UploadedMailFileDto> files, LifeAreaDto area) {
        return mailDomainService.importFiles(files, area);
    }
}
