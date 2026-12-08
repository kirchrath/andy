package de.kirchrath.andy.target.services;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.api.HostPolicy;
import de.kirchrath.andy.platform.api.NotificationKind;
import de.kirchrath.andy.platform.api.Notifications;
import de.kirchrath.andy.platform.api.ResourceReferenceDto;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.target.converter.TargetConverter;
import de.kirchrath.andy.target.data.entity.Target;
import de.kirchrath.andy.target.data.repository.TargetRepository;
import de.kirchrath.andy.target.dto.TargetCreateDto;
import de.kirchrath.andy.target.dto.TargetDto;
import de.kirchrath.andy.target.dto.TargetListDto;
import de.kirchrath.andy.target.dto.TargetTestResultDto;
import de.kirchrath.andy.target.dto.TargetUpdateDto;
import de.kirchrath.andy.target.exception.InvalidTargetException;
import de.kirchrath.andy.target.exception.TargetKindTakenException;
import de.kirchrath.andy.target.exception.TargetNotFoundException;
import de.kirchrath.andy.target.exception.TargetVersionConflictException;
import de.kirchrath.andy.target.outbound.CaldavTargetAccount;
import de.kirchrath.andy.target.outbound.CaldavTargetClient;

/** The targets of the signed-in member in the tenant of the context. */
@Service
@Transactional
public class TargetDomainService {

    private static final Sort LIST_ORDER = Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"));

    private final TargetRepository repository;
    private final TargetConverter converter;
    private final TenantEncryption encryption;
    private final HostPolicy hostPolicy;
    private final CurrentUser currentUser;
    private final CaldavTargetClient client;
    private final Notifications notifications;

    public TargetDomainService(TargetRepository repository, TargetConverter converter, TenantEncryption encryption,
            HostPolicy hostPolicy, CurrentUser currentUser, CaldavTargetClient client, Notifications notifications) {
        this.repository = repository;
        this.converter = converter;
        this.encryption = encryption;
        this.hostPolicy = hostPolicy;
        this.currentUser = currentUser;
        this.client = client;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public TargetListDto listTargets() {
        return new TargetListDto(repository.findByOwner(owner(), LIST_ORDER).stream().map(converter::toDto).toList());
    }

    @Transactional(readOnly = true)
    public TargetDto getTarget(UUID id) {
        return converter.toDto(find(id));
    }

    public ResourceReferenceDto createTarget(TargetCreateDto create) {
        var target = converter.fromCreate(create, owner());
        checkUrl(target.url());
        if (repository.existsByOwnerAndKind(target.owner(), target.kind())) {
            throw new TargetKindTakenException(target.kind());
        }
        target = target.toBuilder().password(encryption.encrypt(create.password())).build();
        return new ResourceReferenceDto(repository.save(target).id());
    }

    /** Without a new password the one set before stays. */
    public TargetDto updateTarget(UUID id, TargetUpdateDto update) {
        var target = find(id);
        if (!target.version().equals(update.version())) {
            throw new TargetVersionConflictException(id, update.version(), target.version());
        }
        var changed = converter.applyUpdate(target, update);
        checkUrl(changed.url());
        if (update.password() != null && !update.password().isBlank()) {
            changed = changed.toBuilder().password(encryption.encrypt(update.password())).build();
        }
        if (!changed.paused()) {
            notifications.resolve(NotificationKind.TARGET_RECONNECT, id);
        }
        return converter.toDto(repository.save(changed));
    }

    /** Signs in and opens the calendar, to show the member whether the target works. */
    @Transactional(readOnly = true)
    public TargetTestResultDto testTarget(UUID id) {
        var target = find(id);
        try {
            checkUrl(target.url());
            client.check(new CaldavTargetAccount(target.name(), URI.create(target.url()), target.username(),
                    encryption.decrypt(target.password())));
            return new TargetTestResultDto(true, null);
        } catch (RuntimeException e) {
            return new TargetTestResultDto(false, String.valueOf(e.getMessage()));
        }
    }

    public void deleteTarget(UUID id) {
        repository.delete(find(id));
        notifications.resolve(NotificationKind.TARGET_RECONNECT, id);
    }

    /** A calendar needs an https address without credentials; the server may reach the host. */
    private void checkUrl(String url) {
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            throw new InvalidTargetException("The address is no URL");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
            throw new InvalidTargetException("A calendar needs an https address with a host and without user info");
        }
        hostPolicy.check(uri.getHost());
    }

    private Target find(UUID id) {
        return repository.findByIdAndOwner(id, owner()).orElseThrow(() -> new TargetNotFoundException(id));
    }

    private String owner() {
        return currentUser.id().orElseThrow(() -> new IllegalStateException("A target needs a signed-in user"));
    }
}
