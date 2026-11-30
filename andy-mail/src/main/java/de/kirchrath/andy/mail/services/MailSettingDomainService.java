package de.kirchrath.andy.mail.services;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.mail.converter.MailSettingConverter;
import de.kirchrath.andy.mail.data.repository.MailAccountSettingRepository;
import de.kirchrath.andy.mail.data.repository.MailDirectorySettingRepository;
import de.kirchrath.andy.mail.dto.MailAccountSettingDataDto;
import de.kirchrath.andy.mail.dto.MailDirectorySettingDataDto;
import de.kirchrath.andy.mail.dto.MailSettingListDto;
import de.kirchrath.andy.mail.dto.MailTestResultDto;
import de.kirchrath.andy.mail.exception.MailFetchException;
import de.kirchrath.andy.mail.exception.MailSettingConflictException;
import de.kirchrath.andy.mail.exception.MailSettingNotFoundException;
import de.kirchrath.andy.mail.outbound.ImapAccount;
import de.kirchrath.andy.mail.outbound.ImapMailClient;

/** The email settings of the local edition: IMAP accounts and watched directories. */
@Service
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
@Transactional
public class MailSettingDomainService {

    private final MailAccountSettingRepository accountRepository;
    private final MailDirectorySettingRepository directoryRepository;
    private final MailSettingConverter mailSettingConverter;
    private final MailSecrets mailSecrets;
    private final ImapMailClient imapMailClient;

    public MailSettingDomainService(
            MailAccountSettingRepository accountRepository,
            MailDirectorySettingRepository directoryRepository,
            MailSettingConverter mailSettingConverter,
            MailSecrets mailSecrets,
            ImapMailClient imapMailClient) {
        this.accountRepository = accountRepository;
        this.directoryRepository = directoryRepository;
        this.mailSettingConverter = mailSettingConverter;
        this.mailSecrets = mailSecrets;
        this.imapMailClient = imapMailClient;
    }

    @Transactional(readOnly = true)
    public MailSettingListDto findMailSettings() {
        var accounts = accountRepository.findAllByOrderByNameAsc().stream()
                .map(setting -> mailSettingConverter.toListItem(setting, mailSecrets.password(setting.name()).isPresent()))
                .toList();
        var directories = directoryRepository.findAllByOrderByNameAsc().stream()
                .map(mailSettingConverter::toListItem)
                .toList();
        return new MailSettingListDto(accounts, directories);
    }

    public void saveAccount(String name, MailAccountSettingDataDto data) {
        if (directoryRepository.existsByName(name)) {
            throw new MailSettingConflictException(name);
        }
        var chosen = mailSettingConverter.toEntity(name, data);
        accountRepository.save(accountRepository.findByName(name)
                .map(existing -> existing.toBuilder()
                        .username(chosen.username())
                        .host(chosen.host())
                        .port(chosen.port())
                        .folder(chosen.folder())
                        .area(chosen.area())
                        .build())
                .orElse(chosen));
    }

    public void deleteAccount(String name) {
        accountRepository.delete(accountRepository.findByName(name).orElseThrow(() -> new MailSettingNotFoundException(name)));
    }

    public void saveDirectory(String name, MailDirectorySettingDataDto data) {
        if (accountRepository.existsByName(name)) {
            throw new MailSettingConflictException(name);
        }
        var chosen = mailSettingConverter.toEntity(name, data);
        directoryRepository.save(directoryRepository.findByName(name)
                .map(existing -> existing.toBuilder().path(chosen.path()).area(chosen.area()).build())
                .orElse(chosen));
    }

    public void deleteDirectory(String name) {
        directoryRepository.delete(
                directoryRepository.findByName(name).orElseThrow(() -> new MailSettingNotFoundException(name)));
    }

    /** Signs in to the account and opens its folder, to show the user whether the setting works. */
    @Transactional(readOnly = true)
    public MailTestResultDto testAccount(String name) {
        var setting = accountRepository.findByName(name).orElseThrow(() -> new MailSettingNotFoundException(name));
        var password = mailSecrets.password(name);
        if (password.isEmpty()) {
            return new MailTestResultDto(false, "No password was handed over for account " + name);
        }
        try {
            imapMailClient.check(new ImapAccount(
                    name, setting.username(), password.get(), setting.host(), setting.port(), setting.folder()));
            return new MailTestResultDto(true, "");
        } catch (MailFetchException exception) {
            return new MailTestResultDto(false, String.valueOf(exception.getCause().getMessage()));
        }
    }
}
