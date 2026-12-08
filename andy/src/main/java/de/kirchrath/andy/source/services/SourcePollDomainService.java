package de.kirchrath.andy.source.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.platform.api.NotificationKind;
import de.kirchrath.andy.platform.api.Notifications;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.source.config.SourceProperties;
import de.kirchrath.andy.source.exception.SourceFetchException;
import de.kirchrath.andy.source.outbound.FetchResult;
import de.kirchrath.andy.source.data.entity.Source;
import de.kirchrath.andy.source.data.entity.SourceCursor;
import de.kirchrath.andy.source.data.repository.SourceCursorRepository;
import de.kirchrath.andy.source.data.repository.SourceRepository;
import de.kirchrath.andy.source.outbound.ImapAccount;
import de.kirchrath.andy.source.outbound.ImapMailClient;
import de.kirchrath.andy.source.outbound.SourceInputPublisher;

/** Reads the sources of the tenant of the context; a failing source does not hold up the others. */
@Service
@Transactional
public class SourcePollDomainService {

    private static final Logger LOG = LoggerFactory.getLogger(SourcePollDomainService.class);

    private final SourceRepository sourceRepository;
    private final SourceCursorRepository cursorRepository;
    private final ImapMailClient client;
    private final SourceInputPublisher publisher;
    private final TenantEncryption encryption;
    private final Notifications notifications;
    private final SourceProperties properties;

    public SourcePollDomainService(SourceRepository sourceRepository, SourceCursorRepository cursorRepository,
            ImapMailClient client, SourceInputPublisher publisher, TenantEncryption encryption,
            Notifications notifications, SourceProperties properties) {
        this.sourceRepository = sourceRepository;
        this.cursorRepository = cursorRepository;
        this.client = client;
        this.publisher = publisher;
        this.encryption = encryption;
        this.notifications = notifications;
        this.properties = properties;
    }

    public void poll() {
        for (var source : sourceRepository.findAll()) {
            try {
                poll(source);
            } catch (RuntimeException e) {
                LOG.warn("Reading source {} failed, it is tried again", source.id(), e);
            }
        }
    }

    /**
     * The cursor moves after the emails were published; if that fails the emails are published again, which the analysis
     * ignores. A failed read counts; the member is told when the sign-in is refused or too many reads failed in a row, and
     * the next successful read takes the notification back.
     */
    private void poll(Source source) {
        var cursor = cursorRepository.findBySourceId(source.id())
                .orElseGet(() -> SourceCursor.builder().sourceId(source.id()).build());
        var account = new ImapAccount(source.name(), source.host(), source.port(), source.username(),
                encryption.decrypt(source.password()), source.mailbox());
        FetchResult result;
        try {
            result = client.fetch(account, source.since(), cursor.uidValidity(),
                    cursor.lastUid() == null ? 0 : cursor.lastUid());
        } catch (SourceFetchException e) {
            failed(source, cursor, e);
            return;
        }
        result.mails().forEach(mail -> publisher.publish(source.id(), result.uidValidity(), mail));
        cursorRepository.save(cursor.toBuilder()
                .uidValidity(result.uidValidity())
                .lastUid(result.lastUid())
                .failures(0)
                .build());
        notifications.resolve(NotificationKind.SOURCE_RECONNECT, source.id());
    }

    private void failed(Source source, SourceCursor cursor, SourceFetchException exception) {
        LOG.warn("Reading source {} failed, it is tried again", source.id(), exception);
        var failures = cursor.failures() + 1;
        cursorRepository.save(cursor.toBuilder().failures(failures).build());
        if (exception.isAuthentication() || failures >= properties.failuresUntilNotification()) {
            notifications.raise(source.owner(), NotificationKind.SOURCE_RECONNECT, source.id(), source.name());
        }
    }
}
