package de.kirchrath.andy.target.services;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.api.HostPolicy;
import de.kirchrath.andy.platform.api.NotificationKind;
import de.kirchrath.andy.platform.api.Notifications;
import de.kirchrath.andy.platform.api.OAuthState;
import de.kirchrath.andy.platform.api.ResourceReferenceDto;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.platform.api.TimeProvider;
import de.kirchrath.andy.target.converter.TargetConverter;
import de.kirchrath.andy.target.data.entity.Target;
import de.kirchrath.andy.target.data.entity.TargetKind;
import de.kirchrath.andy.target.data.entity.TargetSync;
import de.kirchrath.andy.target.data.entity.TargetSyncStatus;
import de.kirchrath.andy.target.data.entity.TargetType;
import de.kirchrath.andy.target.data.repository.TargetRepository;
import de.kirchrath.andy.target.data.repository.TargetShoppingItemRepository;
import de.kirchrath.andy.target.data.repository.TargetSyncRepository;
import de.kirchrath.andy.target.dto.TargetConnectDto;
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
import de.kirchrath.andy.target.outbound.GitTargetAccount;
import de.kirchrath.andy.target.outbound.GitTargetClient;
import de.kirchrath.andy.target.outbound.GoogleTargetClient;
import de.kirchrath.andy.target.outbound.TargetOAuthClient;

/** The targets of the signed-in member in the tenant of the context. */
@Service
@Transactional
public class TargetDomainService {

    /** The purpose of the state of a target that is connected at a provider. */
    public static final String PURPOSE = "target";

    private static final Sort LIST_ORDER = Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"));

    private final TargetRepository repository;
    private final TargetConverter converter;
    private final TenantEncryption encryption;
    private final HostPolicy hostPolicy;
    private final CurrentUser currentUser;
    private final CaldavTargetClient client;
    private final GoogleTargetClient googleClient;
    private final GitTargetClient gitClient;
    private final TargetOAuthClient oauthClient;
    private final OAuthState oauthState;
    private final TenantContext tenantContext;
    private final Notifications notifications;
    private final TargetShoppingItemRepository itemRepository;
    private final TargetSyncRepository syncRepository;
    private final TimeProvider timeProvider;

    public TargetDomainService(TargetRepository repository, TargetConverter converter, TenantEncryption encryption,
            HostPolicy hostPolicy, CurrentUser currentUser, CaldavTargetClient client, GoogleTargetClient googleClient, GitTargetClient gitClient,
            TargetOAuthClient oauthClient, OAuthState oauthState, TenantContext tenantContext,
            Notifications notifications, TargetShoppingItemRepository itemRepository, TargetSyncRepository syncRepository,
            TimeProvider timeProvider) {
        this.repository = repository;
        this.converter = converter;
        this.encryption = encryption;
        this.hostPolicy = hostPolicy;
        this.currentUser = currentUser;
        this.client = client;
        this.googleClient = googleClient;
        this.gitClient = gitClient;
        this.oauthClient = oauthClient;
        this.oauthState = oauthState;
        this.tenantContext = tenantContext;
        this.notifications = notifications;
        this.itemRepository = itemRepository;
        this.syncRepository = syncRepository;
        this.timeProvider = timeProvider;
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
        checkSettings(target, create.password());
        if (repository.existsByOwnerAndKind(target.owner(), target.kind())) {
            throw new TargetKindTakenException(target.kind());
        }
        if (!target.type().isGoogle()) {
            target = target.toBuilder().password(encryption.encrypt(create.password())).build();
        }
        var saved = repository.save(target);
        if (saved.kind() == TargetKind.SHOPPING) {
            fillWithOpenItems(saved);
        }
        return new ResourceReferenceDto(saved.id());
    }

    /** Without a new password the one set before stays. */
    public TargetDto updateTarget(UUID id, TargetUpdateDto update) {
        var target = find(id);
        if (!target.version().equals(update.version())) {
            throw new TargetVersionConflictException(id, update.version(), target.version());
        }
        var changed = converter.applyUpdate(target, update);
        checkSettings(changed, update.password());
        if (!changed.type().isGoogle() && update.password() != null && !update.password().isBlank()) {
            changed = changed.toBuilder().password(encryption.encrypt(update.password())).build();
        }
        if (!changed.paused()) {
            notifications.resolve(NotificationKind.TARGET_RECONNECT, id);
            if (target.paused()) {
                retryFailed(id);
            }
        }
        return converter.toDto(repository.save(changed));
    }

    /** Signs in and opens the calendar, to show the member whether the target works. */
    @Transactional(readOnly = true)
    public TargetTestResultDto testTarget(UUID id) {
        var target = find(id);
        try {
            if (target.type().isGoogle()) {
                checkConnected(target);
                googleClient.check(target.type(), oauthClient.accessToken(encryption.decrypt(target.password())));
            } else if (target.type() == TargetType.MARKDOWN_GIT) {
                checkUrl(target.url());
                gitClient.check(new GitTargetAccount(target.name(), URI.create(target.url()), target.username(),
                        encryption.decrypt(target.password())));
            } else {
                checkUrl(target.url());
                client.check(new CaldavTargetAccount(target.name(), URI.create(target.url()), target.username(),
                        encryption.decrypt(target.password())));
            }
            return new TargetTestResultDto(true, null);
        } catch (RuntimeException e) {
            return new TargetTestResultDto(false, String.valueOf(e.getMessage()));
        }
    }

    /** The address at which the member gives the consent for a target at Google; the callback leads back with the state made here. */
    @Transactional(readOnly = true)
    public TargetConnectDto connectTarget(UUID id) {
        var target = find(id);
        if (!target.type().isGoogle()) {
            throw new InvalidTargetException("Only a target at Google is connected at the provider");
        }
        var state = oauthState.create(tenantContext.current().orElseThrow(), PURPOSE, id, owner());
        return new TargetConnectDto(oauthClient.authorizationUrl(target.type(), state, oauthState.codeVerifier(state)).toString());
    }

    /** The consent was given: the code is swapped for the refresh token, which is kept in place of a password. */
    public void completeConnection(OAuthState.Content content, String code) {
        var target = repository.findByIdAndOwner(content.subjectId(), content.owner())
                .orElseThrow(() -> new TargetNotFoundException(content.subjectId()));
        var token = oauthClient.refreshToken(code, content.codeVerifier());
        repository.save(target.toBuilder().password(encryption.encrypt(token)).paused(false).build());
        notifications.resolve(NotificationKind.TARGET_RECONNECT, target.id());
        retryFailed(target.id());
    }

    /** What failed while the target was paused or not connected does not wait for its backoff any more. */
    private void retryFailed(UUID targetId) {
        var now = timeProvider.now();
        for (var sync : syncRepository.findByTargetIdAndStatus(targetId, TargetSyncStatus.FAILED)) {
            syncRepository.save(sync.toBuilder().attempts(0).nextAttempt(now).build());
        }
    }

    /** A new target of the kind SHOPPING gets every open item of the shopping list once. */
    private void fillWithOpenItems(Target target) {
        var now = timeProvider.now();
        for (var item : itemRepository.findAll()) {
            syncRepository.save(TargetSync.builder().id(UUID.randomUUID()).targetId(target.id()).elementId(item.id())
                    .elementVersion(item.itemVersion()).status(TargetSyncStatus.PENDING).content(item.content()).attempts(0)
                    .nextAttempt(now).build());
        }
    }

    public void deleteTarget(UUID id) {
        repository.delete(find(id));
        notifications.resolve(NotificationKind.TARGET_RECONNECT, id);
    }

    /** The kind must suit the type; a CalDAV calendar or a Git repository needs an address, a user name and a password, a target at Google none. */
    private void checkSettings(Target target, String password) {
        if (!target.type().accepts(target.kind())) {
            throw new InvalidTargetException("A target of this type does not take elements of this kind");
        }
        var given = Stream.of(target.url(), target.username(), password).filter(value -> value != null && !value.isBlank())
                .count();
        if (target.type().isGoogle()) {
            if (given > 0) {
                throw new InvalidTargetException("A target at Google has no address, user name or password");
            }
            return;
        }
        if (target.url() == null || target.username() == null) {
            throw new InvalidTargetException("A CalDAV calendar or a Git repository needs an address and a user name");
        }
        checkUrl(target.url());
    }

    private static void checkConnected(Target target) {
        if (target.password() == null) {
            throw new InvalidTargetException("The target is not connected yet");
        }
    }

    /** A calendar needs an https address without credentials; the server may reach the host. */
    private void checkUrl(String url) {
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            throw new InvalidTargetException("The address is no URL");
        }
        if (!hostPolicy.allowsScheme(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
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
