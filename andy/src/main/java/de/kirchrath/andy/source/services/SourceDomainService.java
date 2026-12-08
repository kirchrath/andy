package de.kirchrath.andy.source.services;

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
import de.kirchrath.andy.source.exception.SourceNotFoundException;
import de.kirchrath.andy.source.exception.SourceVersionConflictException;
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
    private final Notifications notifications;

    public SourceDomainService(SourceRepository repository, SourceConverter converter, TenantEncryption encryption,
            SourceHostPolicy hostPolicy, CurrentUser currentUser, ImapMailClient client,
            Notifications notifications) {
        this.repository = repository;
        this.converter = converter;
        this.encryption = encryption;
        this.hostPolicy = hostPolicy;
        this.currentUser = currentUser;
        this.client = client;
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
        hostPolicy.check(source.host());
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
        hostPolicy.check(changed.host());
        if (update.password() != null && !update.password().isBlank()) {
            changed = changed.toBuilder().password(encryption.encrypt(update.password())).build();
        }
        return converter.toDto(repository.save(changed));
    }

    /** Signs in and opens the mailbox, to show the member whether the source works. */
    @Transactional(readOnly = true)
    public SourceTestResultDto testSource(UUID id) {
        var source = find(id);
        try {
            hostPolicy.check(source.host());
            client.check(new ImapAccount(source.name(), source.host(), source.port(), source.username(),
                    encryption.decrypt(source.password()), source.mailbox()));
            return new SourceTestResultDto(true, null);
        } catch (RuntimeException e) {
            return new SourceTestResultDto(false, String.valueOf(e.getMessage()));
        }
    }

    public void deleteSource(UUID id) {
        repository.delete(find(id));
        notifications.resolve(NotificationKind.SOURCE_RECONNECT, id);
    }

    private Source find(UUID id) {
        return repository.findByIdAndOwner(id, owner()).orElseThrow(() -> new SourceNotFoundException(id));
    }

    private String owner() {
        return currentUser.id().orElseThrow(() -> new IllegalStateException("A source needs a signed-in user"));
    }
}
