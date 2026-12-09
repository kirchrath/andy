package de.kirchrath.andy.target.services;

import java.net.URI;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.platform.api.NotificationKind;
import de.kirchrath.andy.platform.api.Notifications;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.platform.api.TimeProvider;
import de.kirchrath.andy.shopping.api.ShoppingItemEventDto;
import de.kirchrath.andy.target.config.TargetProperties;
import de.kirchrath.andy.target.converter.TargetCalendarConverter;
import de.kirchrath.andy.target.converter.TargetElementConverter;
import de.kirchrath.andy.target.converter.TargetMarkdownConverter;
import de.kirchrath.andy.target.data.entity.Target;
import de.kirchrath.andy.target.data.entity.TargetKind;
import de.kirchrath.andy.target.data.entity.TargetShoppingItem;
import de.kirchrath.andy.target.data.entity.TargetSync;
import de.kirchrath.andy.target.data.entity.TargetSyncStatus;
import de.kirchrath.andy.target.data.entity.TargetType;
import de.kirchrath.andy.target.data.repository.TargetRepository;
import de.kirchrath.andy.target.data.repository.TargetShoppingItemRepository;
import de.kirchrath.andy.target.data.repository.TargetSyncRepository;
import de.kirchrath.andy.target.dto.TargetElement;
import de.kirchrath.andy.target.exception.TargetFailureException;
import de.kirchrath.andy.target.outbound.CaldavTargetAccount;
import de.kirchrath.andy.target.outbound.CaldavTargetClient;
import de.kirchrath.andy.target.outbound.GitTargetAccount;
import de.kirchrath.andy.target.outbound.GitTargetClient;
import de.kirchrath.andy.target.outbound.GoogleTargetClient;
import de.kirchrath.andy.target.outbound.TargetOAuthClient;
import de.kirchrath.andy.task.api.TaskEventDto;

/**
 * Keeps what the targets of the tenant of the context should have (from the events of the elements) and sends it. An element
 * goes to the target of the member who triggered it, of its kind; a paused target keeps collecting and sends nothing.
 */
@Service
@Transactional
public class TargetSyncDomainService {

    private static final Logger LOG = LoggerFactory.getLogger(TargetSyncDomainService.class);
    private static final Sort OLDEST_FIRST = Sort.by(Sort.Order.asc("nextAttempt"), Sort.Order.asc("id"));
    private static final List<TargetSyncStatus> DUE = List.of(TargetSyncStatus.PENDING, TargetSyncStatus.FAILED);

    /** More doublings would not change the capped wait and could overflow. */
    private static final int MAX_DOUBLINGS = 20;

    private final TargetRepository targetRepository;
    private final TargetSyncRepository syncRepository;
    private final TargetShoppingItemRepository itemRepository;
    private final TargetCalendarConverter converter;
    private final TargetElementConverter elementConverter;
    private final CaldavTargetClient client;
    private final GoogleTargetClient googleClient;
    private final TargetOAuthClient oauthClient;
    private final GitTargetClient gitClient;
    private final TargetMarkdownConverter markdownConverter;
    private final TenantEncryption encryption;
    private final TenantContext tenantContext;
    private final Notifications notifications;
    private final TargetProperties properties;
    private final TimeProvider timeProvider;

    public TargetSyncDomainService(TargetRepository targetRepository, TargetSyncRepository syncRepository,
            TargetShoppingItemRepository itemRepository,
            TargetCalendarConverter converter, TargetElementConverter elementConverter, CaldavTargetClient client, GoogleTargetClient googleClient, TargetOAuthClient oauthClient, GitTargetClient gitClient,
            TargetMarkdownConverter markdownConverter, TenantEncryption encryption,
            TenantContext tenantContext, Notifications notifications, TargetProperties properties,
            TimeProvider timeProvider) {
        this.targetRepository = targetRepository;
        this.syncRepository = syncRepository;
        this.itemRepository = itemRepository;
        this.converter = converter;
        this.elementConverter = elementConverter;
        this.client = client;
        this.googleClient = googleClient;
        this.oauthClient = oauthClient;
        this.gitClient = gitClient;
        this.markdownConverter = markdownConverter;
        this.encryption = encryption;
        this.tenantContext = tenantContext;
        this.notifications = notifications;
        this.properties = properties;
        this.timeProvider = timeProvider;
    }

    public void collect(TaskEventDto event) {
        collect(event.data().triggeredBy(), TargetKind.TASK, event.id(), event.audit().version(),
                () -> elementConverter.toElement(event, link("tasks", event.id())));
    }

    public void collect(NoteEventDto event) {
        collect(event.data().triggeredBy(), TargetKind.NOTE, event.id(), event.audit().version(),
                () -> elementConverter.toElement(event, link("notes", event.id())));
    }

    public void collect(AppointmentEventDto event) {
        collect(event.data().triggeredBy(), TargetKind.APPOINTMENT, event.id(), event.audit().version(),
                () -> elementConverter.toElement(event, link("appointments", event.id())));
    }

    /**
     * An item of the shopping list goes to the target of the kind SHOPPING of every member. Open items are kept to fill a target
     * that is made later; an item that is checked or deleted before a target has it is not sent, one that was sent is updated,
     * and a deleted one is removed there. The event of a deleted item has the version of the last change, so it always counts.
     */
    public void collect(ShoppingItemEventDto event) {
        var version = event.audit().version();
        var item = itemRepository.findById(event.id()).orElse(null);
        var data = event.data();
        if (!data.deleted() && item != null && item.itemVersion() >= version) {
            return;
        }
        var content = elementConverter.toJson(elementConverter.toElement(event, shoppingLink()));
        var open = !data.checked() && !data.deleted();
        if (open) {
            itemRepository.save(new TargetShoppingItem(event.id(), version, content, item == null ? null : item.version()));
        } else if (item != null) {
            itemRepository.delete(item);
        }
        for (var target : targetRepository.findByKind(TargetKind.SHOPPING)) {
            collectShopping(target, event.id(), version, content, open, data.deleted());
        }
    }

    private void collectShopping(Target target, UUID itemId, long version, String content, boolean open, boolean deleted) {
        var known = syncRepository.findByTargetIdAndElementId(target.id(), itemId).orElse(null);
        if (known != null && ((known.elementVersion() >= version && !deleted) || known.status() == TargetSyncStatus.GONE)) {
            return;
        }
        if (known == null && !open) {
            return;
        }
        if (deleted && !known.transferred()) {
            syncRepository.delete(known);
            return;
        }
        var sync = known == null ? TargetSync.builder().id(UUID.randomUUID()).targetId(target.id()).elementId(itemId).build()
                : known;
        syncRepository.save(sync.toBuilder().elementVersion(version).status(TargetSyncStatus.PENDING).content(content)
                .attempts(0).nextAttempt(timeProvider.now()).failure(null).build());
    }

    /** An event older than or as old as the one kept is ignored; an element that is gone in the target stays so. */
    private void collect(String triggeredBy, TargetKind kind, UUID elementId, long version,
            java.util.function.Supplier<TargetElement> element) {
        if (triggeredBy == null) {
            return;
        }
        var target = targetRepository.findByOwnerAndKind(triggeredBy, kind).orElse(null);
        if (target == null) {
            return;
        }
        var known = syncRepository.findByTargetIdAndElementId(target.id(), elementId).orElse(null);
        if (known != null && (known.elementVersion() >= version || known.status() == TargetSyncStatus.GONE)) {
            return;
        }
        var now = timeProvider.now();
        var sync = known == null ? TargetSync.builder().id(UUID.randomUUID()).targetId(target.id()).elementId(elementId).build()
                : known;
        syncRepository.save(sync.toBuilder().elementVersion(version).status(TargetSyncStatus.PENDING)
                .content(elementConverter.toJson(element.get())).attempts(0).nextAttempt(now).failure(null).build());
    }

    /** Sends what is due to every target that is not paused; a failing target does not hold up the others. */
    public void send() {
        for (var target : targetRepository.findAll()) {
            if (!target.paused()) {
                try {
                    send(target);
                } catch (RuntimeException e) {
                    LOG.warn("Sending to target {} failed, it is tried again", target.id(), e);
                }
            }
        }
    }

    private void send(Target target) {
        if (target.password() == null) {
            return;
        }
        var now = timeProvider.now();
        var secret = encryption.decrypt(target.password());
        var due = syncRepository.findByTargetIdAndStatusInAndNextAttemptLessThanEqual(target.id(), DUE, now, OLDEST_FIRST,
                Limit.of(properties.maxPerRun()));
        if (due.isEmpty()) {
            return;
        }
        var token = target.type().isGoogle() ? oauthToken(target, secret, due, now) : null;
        if (target.type().isGoogle() && token == null) {
            return;
        }
        var list = GoogleTargetClient.DEFAULT_LIST;
        if (target.type() == TargetType.GOOGLE_TASKS && target.kind() == TargetKind.SHOPPING) {
            try {
                list = googleClient.shoppingList(token);
            } catch (TargetFailureException e) {
                failed(target, due.get(0), e, now);
                return;
            }
        }
        if (target.type() == TargetType.MARKDOWN_GIT) {
            sendFiles(target, secret, due, now);
            return;
        }
        for (var sync : due) {
            try {
                var element = elementConverter.fromJson(sync.content());
                var externalId = transfer(target, secret, token, list, sync, element);
                syncRepository.save(sync.toBuilder().status(externalId.isPresent() ? TargetSyncStatus.DONE : TargetSyncStatus.GONE)
                        .transferred(true).transferredDate(externalId.isPresent() ? now : sync.transferredDate())
                        .externalId(externalId.orElse(sync.externalId())).attempts(0).failure(null).build());
            } catch (TargetFailureException e) {
                failed(target, sync, e, now);
                if (e.isAuthentication()) {
                    return;
                }
            }
        }
    }

    /** All notes that are due go into one commit; the name of the file is kept as the id the target has for the note. */
    private void sendFiles(Target target, String token, List<TargetSync> due, OffsetDateTime now) {
        var files = new ArrayList<GitTargetClient.GitFile>();
        var names = new HashMap<UUID, String>();
        for (var sync : due) {
            var element = elementConverter.fromJson(sync.content());
            var name = sync.externalId() == null ? markdownConverter.fileName(element) : sync.externalId();
            names.put(sync.id(), name);
            files.add(new GitTargetClient.GitFile(name, markdownConverter.toContent(element), sync.transferred()));
        }
        Map<String, Boolean> stored;
        try {
            stored = gitClient.write(new GitTargetAccount(target.name(), URI.create(target.url()), target.username(), token),
                    files);
        } catch (TargetFailureException e) {
            for (var sync : due) {
                failed(target, sync, e, now);
                if (e.isAuthentication()) {
                    return;
                }
            }
            return;
        }
        for (var sync : due) {
            var written = stored.get(names.get(sync.id()));
            syncRepository.save(sync.toBuilder().status(written ? TargetSyncStatus.DONE : TargetSyncStatus.GONE)
                    .transferred(true).transferredDate(written ? now : sync.transferredDate())
                    .externalId(names.get(sync.id())).attempts(0).failure(null).build());
        }
    }

    /** The id the target has for the element (not for notes, which are sent together), or empty if the element is gone there (it was deleted after an earlier transfer). */
    private Optional<String> transfer(Target target, String secret, String token, String list, TargetSync sync,
            TargetElement element) {
        if (element.deleted()) {
            return remove(target, secret, token, list, sync);
        }
        return switch (target.type()) {
            case GOOGLE_CALENDAR -> googleClient.saveEvent(token, element, sync.transferred());
            case GOOGLE_TASKS -> googleClient.saveTask(token, list, element, sync.externalId());
            default -> client.put(new CaldavTargetAccount(target.name(), URI.create(target.url()), target.username(), secret),
                    sync.elementId(), converter.toContent(element), sync.transferred()) ? Optional.of(sync.elementId().toString())
                    : Optional.empty();
        };
    }

    /** Deletes the item in the target; it is gone there afterwards, so the result is always empty. */
    private Optional<String> remove(Target target, String secret, String token, String list, TargetSync sync) {
        if (target.type() == TargetType.GOOGLE_TASKS) {
            googleClient.deleteTask(token, list, sync.externalId());
        } else {
            client.delete(new CaldavTargetAccount(target.name(), URI.create(target.url()), target.username(), secret),
                    sync.elementId());
        }
        return Optional.empty();
    }

    /** A new access token for the target; if Google refuses the refresh token, the failure is kept for what is due. */
    private String oauthToken(Target target, String refreshToken, List<TargetSync> due, OffsetDateTime now) {
        try {
            return oauthClient.accessToken(refreshToken);
        } catch (TargetFailureException e) {
            failed(target, due.get(0), e, now);
            return null;
        }
    }

    /** A refused sign-in pauses the target and tells the member; any other failure waits longer each time. */
    private void failed(Target target, TargetSync sync, TargetFailureException exception, OffsetDateTime now) {
        var attempts = sync.attempts() + 1;
        var wait = attempts > MAX_DOUBLINGS ? properties.backoffMax()
                : min(properties.backoffBase().multipliedBy(1L << attempts), properties.backoffMax());
        syncRepository.save(sync.toBuilder().status(TargetSyncStatus.FAILED).attempts(attempts)
                .nextAttempt(now.plus(wait)).failure(exception.getMessage()).build());
        if (exception.isAuthentication()) {
            targetRepository.save(target.toBuilder().paused(true).build());
            notifications.raise(target.owner(), NotificationKind.TARGET_RECONNECT, target.id(), target.name());
        }
    }

    private String shoppingLink() {
        return properties.publicUrl().replaceAll("/+$", "") + "/t/" + tenantContext.current().orElseThrow() + "/shopping";
    }

    private String link(String path, UUID id) {
        return properties.publicUrl().replaceAll("/+$", "") + "/t/"
                + tenantContext.current().orElseThrow() + "/" + path + "/" + id;
    }

    private static Duration min(Duration a, Duration b) {
        return a.compareTo(b) < 0 ? a : b;
    }
}
