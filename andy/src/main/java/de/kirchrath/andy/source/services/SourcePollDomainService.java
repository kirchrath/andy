package de.kirchrath.andy.source.services;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.platform.api.ElementKind;
import de.kirchrath.andy.platform.api.ElementTypes;
import de.kirchrath.andy.platform.api.NotificationKind;
import de.kirchrath.andy.platform.api.Notifications;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.platform.api.TimeProvider;
import de.kirchrath.andy.source.config.SourceProperties;
import de.kirchrath.andy.source.exception.SourceFetchException;
import de.kirchrath.andy.source.outbound.CaldavAccount;
import de.kirchrath.andy.source.outbound.CaldavClient;
import de.kirchrath.andy.source.outbound.CalendarEntry;
import de.kirchrath.andy.source.outbound.CalendarParser;
import de.kirchrath.andy.source.outbound.CalendarResource;
import de.kirchrath.andy.source.outbound.SourceElementPublisher;
import de.kirchrath.andy.source.data.entity.Source;
import de.kirchrath.andy.source.data.entity.SourceCursor;
import de.kirchrath.andy.source.data.entity.SourceElement;
import de.kirchrath.andy.source.data.entity.SourceElementKind;
import de.kirchrath.andy.source.data.entity.SourceType;
import de.kirchrath.andy.source.data.repository.SourceElementRepository;
import de.kirchrath.andy.source.data.repository.SourceCursorRepository;
import de.kirchrath.andy.source.data.repository.SourceRepository;
import de.kirchrath.andy.source.outbound.CalendarApis;
import de.kirchrath.andy.source.outbound.GitRepositories;
import de.kirchrath.andy.source.outbound.ImapAccounts;
import de.kirchrath.andy.source.outbound.OAuthClient;
import de.kirchrath.andy.source.outbound.ImapMailClient;
import de.kirchrath.andy.source.outbound.SourceInputPublisher;

/** Reads the sources of the tenant of the context; a failing source does not hold up the others. */
@Service
@Transactional
public class SourcePollDomainService {

    /** How far into the future series of a calendar are expanded. */
    private static final int CALENDAR_MONTHS = 12;
    private static final String EVENTS = "events";
    private static final String TASKS = "tasks";

    /** More doublings would not change the capped wait and could overflow. */
    private static final int MAX_DOUBLINGS = 20;

    private static final Logger LOG = LoggerFactory.getLogger(SourcePollDomainService.class);

    private final SourceRepository sourceRepository;
    private final SourceCursorRepository cursorRepository;
    private final ImapMailClient client;
    private final SourceInputPublisher publisher;
    private final TenantEncryption encryption;
    private final Notifications notifications;
    private final SourceProperties properties;
    private final CaldavClient caldavClient;
    private final CalendarParser calendarParser;
    private final SourceElementRepository elementRepository;
    private final SourceElementPublisher elementPublisher;
    private final ElementTypes elementTypes;
    private final TimeProvider timeProvider;
    private final ImapAccounts imapAccounts;
    private final OAuthClient oauthClient;
    private final CalendarApis calendarApis;
    private final GitRepositories gitRepositories;

    public SourcePollDomainService(SourceRepository sourceRepository, SourceCursorRepository cursorRepository,
            ImapMailClient client, SourceInputPublisher publisher, TenantEncryption encryption,
            Notifications notifications, SourceProperties properties, CaldavClient caldavClient,
            CalendarParser calendarParser, SourceElementRepository elementRepository,
            SourceElementPublisher elementPublisher, ElementTypes elementTypes, TimeProvider timeProvider,
            ImapAccounts imapAccounts, OAuthClient oauthClient, CalendarApis calendarApis,
            GitRepositories gitRepositories) {
        this.sourceRepository = sourceRepository;
        this.cursorRepository = cursorRepository;
        this.client = client;
        this.publisher = publisher;
        this.encryption = encryption;
        this.notifications = notifications;
        this.properties = properties;
        this.caldavClient = caldavClient;
        this.calendarParser = calendarParser;
        this.elementRepository = elementRepository;
        this.elementPublisher = elementPublisher;
        this.elementTypes = elementTypes;
        this.timeProvider = timeProvider;
        this.imapAccounts = imapAccounts;
        this.oauthClient = oauthClient;
        this.calendarApis = calendarApis;
        this.gitRepositories = gitRepositories;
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
     * The position of the source moves after the entries were published; if that fails they are published again, which the
     * receivers ignore. A failed read counts; the member is told when the sign-in is refused or too many reads failed in a
     * row, and the next successful read takes the notification back.
     */
    private void poll(Source source) {
        var cursor = cursorRepository.findBySourceId(source.id())
                .orElseGet(() -> SourceCursor.builder().sourceId(source.id()).build());
        var now = timeProvider.now();
        if (source.password() == null) {
            return;
        }
        if (cursor.nextAttempt() != null && now.isBefore(cursor.nextAttempt())) {
            return;
        }
        SourceCursor read;
        try {
            read = switch (source.type()) {
                case CALENDAR_CALDAV -> readCalendar(source, cursor);
                case CALENDAR_GOOGLE, CALENDAR_MICROSOFT -> readProviderCalendar(source, cursor);
                case MARKDOWN_GIT -> readRepository(source, cursor);
                default -> readMails(source, cursor);
            };
        } catch (SourceFetchException e) {
            failed(source, cursor, e, now);
            return;
        }
        cursorRepository.save(read.toBuilder().failures(0).nextAttempt(null).build());
        notifications.resolve(NotificationKind.SOURCE_RECONNECT, source.id());
    }

    private SourceCursor readMails(Source source, SourceCursor cursor) {
        var account = imapAccounts.of(source);
        var result = client.fetch(account, source.since(), cursor.uidValidity(),
                cursor.lastUid() == null ? 0 : cursor.lastUid());
        var exclusions = MailExclusions.of(source);
        var skipped = 0;
        for (var mail : result.mails()) {
            if (exclusions.excludes(mail)) {
                skipped++;
            } else {
                publisher.publish(source.id(), source.owner(), result.uidValidity(), mail);
            }
        }
        return cursor.toBuilder().uidValidity(result.uidValidity()).lastUid(result.lastUid())
                .skippedMails(cursor.skippedMails() + skipped).build();
    }

    private SourceCursor readCalendar(Source source, SourceCursor cursor) {
        var account = new CaldavAccount(source.name(), URI.create(source.url()), source.username(),
                encryption.decrypt(source.password()));
        var now = timeProvider.now();
        var full = cursor.syncToken() == null || cursor.fullReadAt() == null
                || !now.isBefore(cursor.fullReadAt().plus(properties.calendarFullReadInterval()));
        var changes = caldavClient.sync(account, full ? null : cursor.syncToken());
        var zone = ZoneId.systemDefault();
        var until = timeProvider.now().atZoneSameInstant(zone).plusMonths(CALENDAR_MONTHS);
        for (var resource : changes.changed()) {
            apply(source, resource, until, zone);
        }
        changes.removed().forEach(href -> apply(source, new CalendarResource(href, null), until, zone));
        var fullRead = changes.full() ? now : cursor.fullReadAt();
        return cursor.toBuilder().syncToken(changes.syncToken()).fullReadAt(fullRead).build();
    }

    /**
     * A repository is cloned only if its default branch moved since the last read; each Markdown file that is new or changed
     * (another hash) is handed to the analysis as an input, files that are gone make nothing.
     */
    private SourceCursor readRepository(Source source, SourceCursor cursor) {
        var url = URI.create(source.url());
        var token = encryption.decrypt(source.password());
        var head = gitRepositories.head(url, source.username(), token);
        if (head.equals(cursor.syncToken())) {
            return cursor;
        }
        for (var document : gitRepositories.read(url, source.username(), token)) {
            var hash = hash(document.text());
            var known = elementRepository.findBySourceIdAndHref(source.id(), document.path());
            if (known.stream().noneMatch(element -> hash.equals(element.contentHash()))) {
                publisher.publish(source.id(), source.owner(), document.path(), hash, document.text());
                elementRepository.save((known.isEmpty() ? SourceElement.builder().id(UUID.randomUUID())
                        .sourceId(source.id()).href(document.path()).kind(SourceElementKind.DOCUMENT)
                        : known.getFirst().toBuilder()).contentHash(hash).build());
            }
        }
        return cursor.toBuilder().syncToken(head).build();
    }

    /** Google and Microsoft are read as a whole each time; what did not change (same hash) is not sent again. */
    private SourceCursor readProviderCalendar(Source source, SourceCursor cursor) {
        var token = oauthClient.accessToken(source.type(), encryption.decrypt(source.password()));
        var zone = ZoneId.systemDefault();
        var until = timeProvider.now().atZoneSameInstant(zone).plusMonths(CALENDAR_MONTHS);
        var content = calendarApis.read(source.type(), token, source.since(), until, zone);
        applyEntries(source, EVENTS, content.events());
        applyEntries(source, TASKS, content.tasks());
        return cursor;
    }

    /** The elements of an entry; those the entry does not make any more (a deleted entry makes none) are reported gone. */
    private void apply(Source source, CalendarResource resource, ZonedDateTime until, ZoneId zone) {
        List<CalendarEntry> entries = List.of();
        if (resource.calendarData() != null) {
            try {
                entries = calendarParser.parse(resource.calendarData(), source.since(), until, zone);
            } catch (SourceFetchException e) {
                LOG.warn("The entry {} of source {} cannot be read, it is skipped", resource.href(), source.id(), e);
                return;
            }
        }
        applyEntries(source, resource.href(), entries);
    }

    private void applyEntries(Source source, String href, List<CalendarEntry> entries) {
        var known = new HashMap<UUID, SourceElement>();
        elementRepository.findBySourceIdAndHref(source.id(), href).forEach(row -> known.put(row.id(), row));
        var current = new HashSet<UUID>();
        for (var entry : entries) {
            var kind = entry instanceof CalendarEntry.Event ? SourceElementKind.APPOINTMENT : SourceElementKind.TASK;
            if (!elementTypes.isEnabled(ElementKind.valueOf(kind.name()))) {
                continue;
            }
            var id = UUID.nameUUIDFromBytes((source.id() + ":" + entry.key()).getBytes(StandardCharsets.UTF_8));
            current.add(id);
            var hash = hash(entry);
            var before = known.get(id);
            if (before != null && !before.deleted() && hash.equals(before.contentHash())) {
                continue;
            }
            var revision = nextRevision(before);
            elementRepository.save(row(before, id, source, href, kind, revision, hash));
            elementPublisher.publish(entry, id, source.id(), source.owner(), revision);
        }
        known.values().stream().filter(row -> !row.deleted() && !current.contains(row.id())).forEach(row -> {
            var revision = row.revision() + 1;
            elementRepository.save(row.toBuilder().revision(revision).deleted(true).build());
            elementPublisher.publishDeleted(row.kind(), row.id(), source.id(), source.owner(), revision);
        });
    }

    private static long nextRevision(SourceElement known) {
        return known == null ? 1 : known.revision() + 1;
    }

    private static SourceElement row(SourceElement known, UUID id, Source source, String href, SourceElementKind kind,
            long revision, String hash) {
        return (known == null ? SourceElement.builder().id(id).sourceId(source.id()).href(href).kind(kind) : known.toBuilder())
                .revision(revision)
                .deleted(false)
                .contentHash(hash)
                .build();
    }

    private static String hash(CalendarEntry entry) {
        return hash(entry.toString());
    }

    private static String hash(String text) {
        return UUID.nameUUIDFromBytes(text.getBytes(StandardCharsets.UTF_8)).toString();
    }

    /** A rate limit only makes the source wait; any other failure counts and makes it wait longer each time. */
    private void failed(Source source, SourceCursor cursor, SourceFetchException exception, OffsetDateTime now) {
        LOG.warn("Reading source {} failed, it is tried again", source.id(), exception);
        if (exception.retryAfter() != null) {
            var wait = exception.retryAfter().compareTo(properties.backoffBase()) < 0 ? properties.backoffBase()
                    : exception.retryAfter();
            cursorRepository.save(cursor.toBuilder().nextAttempt(now.plus(min(wait, properties.backoffMax()))).build());
            return;
        }
        var failures = cursor.failures() + 1;
        var wait = failures > MAX_DOUBLINGS ? properties.backoffMax()
                : min(properties.backoffBase().multipliedBy(1L << failures), properties.backoffMax());
        cursorRepository.save(cursor.toBuilder().failures(failures).nextAttempt(now.plus(wait)).build());
        if (exception.isAuthentication() || failures >= properties.failuresUntilNotification()) {
            notifications.raise(source.owner(), NotificationKind.SOURCE_RECONNECT, source.id(), source.name());
        }
    }

    private static Duration min(Duration a, Duration b) {
        return a.compareTo(b) < 0 ? a : b;
    }
}
