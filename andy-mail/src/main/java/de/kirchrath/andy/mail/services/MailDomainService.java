package de.kirchrath.andy.mail.services;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.mail.config.MailProperties;
import de.kirchrath.andy.mail.converter.EmailConverter;
import de.kirchrath.andy.mail.data.entity.Mailbox;
import de.kirchrath.andy.mail.data.entity.MailboxStatus;
import de.kirchrath.andy.mail.data.repository.EmailRepository;
import de.kirchrath.andy.mail.data.repository.MailboxRepository;
import de.kirchrath.andy.mail.exception.MailFetchException;
import de.kirchrath.andy.mail.exception.MailFileException;
import de.kirchrath.andy.mail.outbound.EmailFileParser;
import de.kirchrath.andy.mail.outbound.MailDirectoryClient;
import de.kirchrath.andy.mail.outbound.FetchedEmail;
import de.kirchrath.andy.mail.outbound.ImapAccount;
import de.kirchrath.andy.mail.outbound.ImapMailClient;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@Transactional
public class MailDomainService {

    private static final long DIRECTORY_UID_VALIDITY = 1;

    private final MailProperties mailProperties;
    private final MailboxRepository mailboxRepository;
    private final EmailRepository emailRepository;
    private final ImapMailClient imapMailClient;
    private final MailDirectoryClient mailDirectoryClient;
    private final EmailFileParser emailFileParser;
    private final EmailConverter emailConverter;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;

    public MailDomainService(
            MailProperties mailProperties,
            MailboxRepository mailboxRepository,
            EmailRepository emailRepository,
            ImapMailClient imapMailClient,
            MailDirectoryClient mailDirectoryClient,
            EmailFileParser emailFileParser,
            EmailConverter emailConverter,
            TimeProvider timeProvider,
            ApplicationEventPublisher eventPublisher) {
        this.mailProperties = mailProperties;
        this.mailboxRepository = mailboxRepository;
        this.emailRepository = emailRepository;
        this.imapMailClient = imapMailClient;
        this.mailDirectoryClient = mailDirectoryClient;
        this.emailFileParser = emailFileParser;
        this.emailConverter = emailConverter;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public List<String> findAccountNames() {
        return mailProperties.accounts().keySet().stream().sorted().toList();
    }

    @Transactional(readOnly = true)
    public List<String> findDirectoryNames() {
        return mailProperties.directories().keySet().stream().sorted().toList();
    }

    /**
     * Takes over the emails that were written as text files into the directory: each is saved, published and then
     * deleted once committed. A file that was taken over before (same Message-Id or same content) is only deleted.
     * A file that cannot be read stays, is logged and does not stop the other files.
     */
    public void pollDirectory(String name) {
        var directory = mailProperties.directories().get(name);
        var mailbox = mailboxRepository.findByAccount(name)
                .orElseGet(() -> mailboxRepository.save(Mailbox.builder()
                        .account(name)
                        .address(directory.path().toString())
                        .folder(directory.path().toString())
                        .uidValidity(DIRECTORY_UID_VALIDITY)
                        .lastUid(0L)
                        .status(MailboxStatus.OK)
                        .build()));
        var lastUid = mailbox.lastUid();
        try {
            var saved = 0;
            for (var path : mailDirectoryClient.findFiles(directory.path(), directory.stableAfter())) {
                try {
                    var file = mailDirectoryClient.read(path);
                    var fetched = emailFileParser.parse(file.content());
                    var id = directoryEmailId(name, fetched, file.content());
                    if (!emailRepository.existsById(id)) {
                        var email = emailRepository.save(emailConverter.toEmail(
                                mailbox.id(), directory.area(), DIRECTORY_UID_VALIDITY, fetched.withUid(++lastUid))
                                .withId(id));
                        eventPublisher.publishEvent(new EmailSavedEvent(emailConverter.toEvent(email, mailbox)));
                        saved++;
                    }
                    mailDirectoryClient.deleteAfterCommit(path);
                } catch (MailFileException exception) {
                    log.warn("File {} of directory {} is left unread", path, name, exception);
                }
            }
            mailbox = mailbox.toBuilder().status(MailboxStatus.OK).failures(0).lastError(null).build();
            log.debug("Took over {} email(s) of directory {}", saved, name);
        } catch (MailFileException exception) {
            log.warn("Polling directory {} failed", name, exception);
            mailbox = mailbox.toBuilder()
                    .status(MailboxStatus.FAILED)
                    .failures(mailbox.failures() + 1)
                    .lastError(exception.getCause().getMessage())
                    .build();
        }
        mailboxRepository.save(mailbox.toBuilder()
                .lastUid(lastUid)
                .address(directory.path().toString())
                .folder(directory.path().toString())
                .lastPolledDate(timeProvider.now())
                .build());
    }

    /** The same email always gets the same id: from the Message-Id, without one from the whole content of the file. */
    private UUID directoryEmailId(String name, FetchedEmail fetched, byte[] content) {
        var key = fetched.messageId() != null ? fetched.messageId() : new String(content, StandardCharsets.UTF_8);
        return UUID.nameUUIDFromBytes((name + "\n" + key).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Fetches the emails that arrived since the last poll. The first poll of an account and a changed UIDVALIDITY
     * only remember the current state, so older emails are never fetched. Failures are kept on the mailbox.
     */
    public void poll(String accountName) {
        var account = account(accountName);
        var mailbox = mailboxRepository.findByAccount(accountName)
                .orElseGet(() -> mailboxRepository.save(Mailbox.builder()
                        .account(accountName)
                        .address(account.username())
                        .folder(account.folder())
                        .status(MailboxStatus.OK)
                        .build()));
        try {
            var result = imapMailClient.fetch(account, mailbox.uidValidity(), mailbox.lastUid());
            if (mailbox.uidValidity() != null && mailbox.uidValidity() != result.uidValidity()) {
                log.warn("UIDVALIDITY of account {} changed, continuing with new emails only", accountName);
            }
            for (var fetched : result.emails()) {
                var email = emailRepository.save(emailConverter.toEmail(
                        mailbox.id(), mailProperties.accounts().get(accountName).area(), result.uidValidity(), fetched));
                eventPublisher.publishEvent(new EmailSavedEvent(emailConverter.toEvent(email, mailbox)));
            }
            mailbox = mailbox.toBuilder()
                    .uidValidity(result.uidValidity())
                    .lastUid(result.lastUid())
                    .status(MailboxStatus.OK)
                    .failures(0)
                    .lastError(null)
                    .build();
            log.debug("Fetched {} new email(s) of account {}", result.emails().size(), accountName);
        } catch (MailFetchException exception) {
            log.warn("Polling account {} failed", accountName, exception);
            mailbox = mailbox.toBuilder()
                    .status(MailboxStatus.FAILED)
                    .failures(mailbox.failures() + 1)
                    .lastError(exception.getCause().getMessage())
                    .build();
        }
        mailboxRepository.save(mailbox.toBuilder()
                .address(account.username())
                .folder(account.folder())
                .lastPolledDate(timeProvider.now())
                .build());
    }

    private ImapAccount account(String name) {
        var account = mailProperties.accounts().get(name);
        var defaults = mailProperties.defaults();
        return new ImapAccount(
                name,
                account.username(),
                account.password(),
                account.host() == null ? defaults.host() : account.host(),
                account.port() == null ? defaults.port() : account.port(),
                account.folder() == null ? defaults.folder() : account.folder());
    }
}
