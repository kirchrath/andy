package de.kirchrath.andy.mail.services;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.mail.config.MailProperties;
import de.kirchrath.andy.mail.config.MailSources;
import de.kirchrath.andy.mail.data.repository.MailAccountSettingRepository;
import de.kirchrath.andy.mail.data.repository.MailDirectorySettingRepository;

/** The accounts and directories the user set up in the application (local edition); passwords come from the secret store. */
@Component
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
@Transactional(propagation = Propagation.MANDATORY)
public class DatabaseMailSources implements MailSources {

    private final MailAccountSettingRepository accountRepository;
    private final MailDirectorySettingRepository directoryRepository;
    private final MailSecrets mailSecrets;

    public DatabaseMailSources(
            MailAccountSettingRepository accountRepository,
            MailDirectorySettingRepository directoryRepository,
            MailSecrets mailSecrets) {
        this.accountRepository = accountRepository;
        this.directoryRepository = directoryRepository;
        this.mailSecrets = mailSecrets;
    }

    @Override
    public Map<String, MailProperties.Account> accounts() {
        var accounts = new LinkedHashMap<String, MailProperties.Account>();
        accountRepository.findAllByOrderByNameAsc().forEach(setting -> accounts.put(
                setting.name(),
                new MailProperties.Account(
                        setting.username(),
                        mailSecrets.password(setting.name()).orElse(null),
                        setting.host(),
                        setting.port(),
                        setting.folder(),
                        setting.area())));
        return accounts;
    }

    @Override
    public Map<String, MailProperties.Directory> directories() {
        var directories = new LinkedHashMap<String, MailProperties.Directory>();
        directoryRepository.findAllByOrderByNameAsc().forEach(setting -> directories.put(
                setting.name(), new MailProperties.Directory(Path.of(setting.path()), setting.area(), null)));
        return directories;
    }

    /** Every account of the local edition sets its server itself. */
    @Override
    public MailProperties.Server defaults() {
        return new MailProperties.Server(null, null, null);
    }
}
