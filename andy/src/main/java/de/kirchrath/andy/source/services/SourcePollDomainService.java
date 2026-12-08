package de.kirchrath.andy.source.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.platform.api.TenantEncryption;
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

    public SourcePollDomainService(SourceRepository sourceRepository, SourceCursorRepository cursorRepository,
            ImapMailClient client, SourceInputPublisher publisher, TenantEncryption encryption) {
        this.sourceRepository = sourceRepository;
        this.cursorRepository = cursorRepository;
        this.client = client;
        this.publisher = publisher;
        this.encryption = encryption;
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
     * ignores.
     */
    private void poll(Source source) {
        var cursor = cursorRepository.findBySourceId(source.id());
        var account = new ImapAccount(source.name(), source.host(), source.port(), source.username(),
                encryption.decrypt(source.password()), source.mailbox());
        var result = client.fetch(account, source.since(), cursor.map(SourceCursor::uidValidity).orElse(null),
                cursor.map(SourceCursor::lastUid).orElse(0L));
        result.mails().forEach(mail -> publisher.publish(source.id(), result.uidValidity(), mail));
        cursorRepository.save(cursor.orElseGet(() -> SourceCursor.builder().sourceId(source.id()).build()).toBuilder()
                .uidValidity(result.uidValidity())
                .lastUid(result.lastUid())
                .build());
    }
}
