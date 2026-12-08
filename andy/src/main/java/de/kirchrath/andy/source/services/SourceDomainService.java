package de.kirchrath.andy.source.services;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.UUID;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.api.NotificationKind;
import de.kirchrath.andy.platform.api.Notifications;
import de.kirchrath.andy.platform.api.ResourceReferenceDto;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.source.converter.SourceConverter;
import de.kirchrath.andy.source.data.entity.Source;
import de.kirchrath.andy.source.data.repository.SourceRepository;
import de.kirchrath.andy.source.dto.SourceCreateDto;
import de.kirchrath.andy.source.dto.SourceDto;
import de.kirchrath.andy.source.dto.SourceListDto;
import de.kirchrath.andy.source.dto.SourceUpdateDto;
import de.kirchrath.andy.source.dto.SourceTestResultDto;
import de.kirchrath.andy.source.data.entity.SourceType;
import de.kirchrath.andy.source.exception.InvalidSourceException;
import de.kirchrath.andy.source.exception.SourceNotFoundException;
import de.kirchrath.andy.source.exception.SourceVersionConflictException;
import de.kirchrath.andy.source.outbound.CaldavAccount;
import de.kirchrath.andy.source.outbound.CaldavClient;
import de.kirchrath.andy.source.outbound.ImapAccount;
import de.kirchrath.andy.source.outbound.ImapMailClient;

/** The sources of the signed-in member in the tenant of the context; nobody sees the sources of another member. */
@Service
@Transactional
public class SourceDomainService {

    private static final Sort LIST_ORDER = Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"));

    private final SourceRepository repository;
    private final SourceConverter converter;
    private final TenantEncryption encryption;
    private final SourceHostPolicy hostPolicy;
    private final CurrentUser currentUser;
    private final ImapMailClient client;
    private final CaldavClient caldavClient;
    private final Notifications notifications;

    public SourceDomainService(SourceRepository repository, SourceConverter converter, TenantEncryption encryption,
            SourceHostPolicy hostPolicy, CurrentUser currentUser, ImapMailClient client,
            CaldavClient caldavClient, Notifications notifications) {
        this.repository = repository;
        this.converter = converter;
        this.encryption = encryption;
        this.hostPolicy = hostPolicy;
        this.currentUser = currentUser;
        this.client = client;
        this.caldavClient = caldavClient;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public SourceListDto listSources() {
        var items = repository.findByOwner(owner(), LIST_ORDER).stream().map(converter::toDto).toList();
        return new SourceListDto(items);
    }

    @Transactional(readOnly = true)
    public SourceDto getSource(UUID id) {
        return converter.toDto(find(id));
    }

    public ResourceReferenceDto createSource(SourceCreateDto create) {
        var source = converter.fromCreate(create, owner());
        checkTarget(source);
        source = source.toBuilder().password(encryption.encrypt(create.password())).build();
        return new ResourceReferenceDto(repository.save(source).id());
    }

    /** Without a new password the one set before stays. */
    public SourceDto updateSource(UUID id, SourceUpdateDto update) {
        var source = find(id);
        if (!source.version().equals(update.version())) {
            throw new SourceVersionConflictException(id, update.version(), source.version());
        }
        var changed = converter.applyUpdate(source, update);
        checkTarget(changed);
        if (update.password() != null && !update.password().isBlank()) {
            changed = changed.toBuilder().password(encryption.encrypt(update.password())).build();
        }
        return converter.toDto(repository.save(changed));
    }

    /** Signs in and opens the mailbox or the calendar, to show the member whether the source works. */
    @Transactional(readOnly = true)
    public SourceTestResultDto testSource(UUID id) {
        var source = find(id);
        try {
            checkTarget(source);
            var password = encryption.decrypt(source.password());
            if (source.type() == SourceType.CALENDAR_CALDAV) {
                caldavClient.check(new CaldavAccount(source.name(), URI.create(source.url()), source.username(), password));
            } else {
                client.check(new ImapAccount(source.name(), source.host(), source.port(), source.username(), password,
                        source.mailbox()));
            }
            return new SourceTestResultDto(true, null);
        } catch (RuntimeException e) {
            return new SourceTestResultDto(false, String.valueOf(e.getMessage()));
        }
    }

    public void deleteSource(UUID id) {
        repository.delete(find(id));
        notifications.resolve(NotificationKind.SOURCE_RECONNECT, id);
    }

    /** A mail source needs a host, a calendar source an https address without credentials; the server may reach the host. */
    private void checkTarget(Source source) {
        if (source.type() == SourceType.CALENDAR_CALDAV) {
            var uri = parse(source.url());
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
                throw new InvalidSourceException("A calendar needs an https address with a host and without user info");
            }
            hostPolicy.check(uri.getHost());
        } else {
            if (source.host() == null) {
                throw new InvalidSourceException("A mail source needs a host");
            }
            hostPolicy.check(source.host());
        }
    }

    private static URI parse(String url) {
        try {
            return new URI(url == null ? "" : url);
        } catch (URISyntaxException e) {
            throw new InvalidSourceException("The address is no URL");
        }
    }

    private Source find(UUID id) {
        return repository.findByIdAndOwner(id, owner()).orElseThrow(() -> new SourceNotFoundException(id));
    }

    private String owner() {
        return currentUser.id().orElseThrow(() -> new IllegalStateException("A source needs a signed-in user"));
    }
}
