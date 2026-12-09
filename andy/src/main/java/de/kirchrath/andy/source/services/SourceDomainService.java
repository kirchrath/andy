package de.kirchrath.andy.source.services;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.UUID;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.api.HostPolicy;
import de.kirchrath.andy.platform.api.NotificationKind;
import de.kirchrath.andy.platform.api.OAuthState;
import de.kirchrath.andy.platform.api.Notifications;
import de.kirchrath.andy.platform.api.ResourceReferenceDto;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.source.converter.SourceConverter;
import de.kirchrath.andy.source.data.entity.Source;
import de.kirchrath.andy.source.data.entity.SourceCursor;
import de.kirchrath.andy.source.data.repository.SourceCursorRepository;
import de.kirchrath.andy.source.data.repository.SourceRepository;
import de.kirchrath.andy.source.dto.SourceConnectDto;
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
import de.kirchrath.andy.source.outbound.CalendarApis;
import de.kirchrath.andy.source.outbound.GitRepositories;
import de.kirchrath.andy.source.outbound.CaldavClient;
import de.kirchrath.andy.source.outbound.ImapAccounts;
import de.kirchrath.andy.source.outbound.ImapMailClient;
import de.kirchrath.andy.source.outbound.OAuthClient;

/** The sources of the signed-in member in the tenant of the context; nobody sees the sources of another member. */
@Service
@Transactional
public class SourceDomainService {

    /** The purpose of the state of a source that is connected at a provider. */
    public static final String PURPOSE = "source";

    private static final Sort LIST_ORDER = Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"));

    private final SourceRepository repository;
    private final SourceCursorRepository cursorRepository;
    private final SourceConverter converter;
    private final TenantEncryption encryption;
    private final HostPolicy hostPolicy;
    private final CurrentUser currentUser;
    private final ImapMailClient client;
    private final CaldavClient caldavClient;
    private final ImapAccounts imapAccounts;
    private final OAuthClient oauthClient;
    private final CalendarApis calendarApis;
    private final OAuthState oauthState;
    private final TenantContext tenantContext;
    private final Notifications notifications;
    private final GitRepositories gitRepositories;

    public SourceDomainService(SourceRepository repository, SourceCursorRepository cursorRepository, SourceConverter converter, TenantEncryption encryption,
            HostPolicy hostPolicy, CurrentUser currentUser, ImapMailClient client,
            CaldavClient caldavClient, ImapAccounts imapAccounts, OAuthClient oauthClient, CalendarApis calendarApis,
            OAuthState oauthState, TenantContext tenantContext, Notifications notifications,
            GitRepositories gitRepositories) {
        this.repository = repository;
        this.cursorRepository = cursorRepository;
        this.converter = converter;
        this.encryption = encryption;
        this.hostPolicy = hostPolicy;
        this.currentUser = currentUser;
        this.client = client;
        this.caldavClient = caldavClient;
        this.imapAccounts = imapAccounts;
        this.oauthClient = oauthClient;
        this.calendarApis = calendarApis;
        this.oauthState = oauthState;
        this.tenantContext = tenantContext;
        this.notifications = notifications;
        this.gitRepositories = gitRepositories;
    }

    @Transactional(readOnly = true)
    public SourceListDto listSources() {
        var items = repository.findByOwner(owner(), LIST_ORDER).stream().map(this::toDto).toList();
        return new SourceListDto(items);
    }

    @Transactional(readOnly = true)
    public SourceDto getSource(UUID id) {
        return toDto(find(id));
    }

    public ResourceReferenceDto createSource(SourceCreateDto create) {
        var source = converter.fromCreate(create, owner());
        checkTarget(source);
        if (!source.type().isOAuth()) {
            if (create.password() == null || create.password().isBlank()) {
                throw new InvalidSourceException("A source needs a password");
            }
            source = source.toBuilder().password(encryption.encrypt(create.password())).build();
        }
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
        return toDto(repository.save(changed));
    }

    private SourceDto toDto(Source source) {
        var skipped = cursorRepository.findBySourceId(source.id()).map(SourceCursor::skippedMails).orElse(0L);
        return converter.toDto(source, skipped);
    }

    /** Signs in and opens the mailbox or the calendar, to show the member whether the source works. */
    @Transactional(readOnly = true)
    public SourceTestResultDto testSource(UUID id) {
        var source = find(id);
        try {
            checkTarget(source);
            if (source.password() == null) {
                throw new InvalidSourceException("The source is not connected yet");
            }
            if (source.type() == SourceType.CALENDAR_CALDAV) {
                caldavClient.check(new CaldavAccount(source.name(), URI.create(source.url()), source.username(),
                        encryption.decrypt(source.password())));
            } else if (source.type() == SourceType.MARKDOWN_GIT) {
                gitRepositories.head(URI.create(source.url()), source.username(), encryption.decrypt(source.password()));
            } else if (source.type().isCalendar()) {
                var token = oauthClient.accessToken(source.type(), encryption.decrypt(source.password()));
                calendarApis.read(source.type(), token, java.time.LocalDate.now(), java.time.ZonedDateTime.now().plusDays(1),
                        java.time.ZoneId.systemDefault());
            } else {
                client.check(imapAccounts.of(source));
            }
            return new SourceTestResultDto(true, null);
        } catch (RuntimeException e) {
            return new SourceTestResultDto(false, String.valueOf(e.getMessage()));
        }
    }

    /** The address at which the member gives the consent; the callback leads back with the state made here. */
    @Transactional(readOnly = true)
    public SourceConnectDto connectSource(UUID id) {
        var source = find(id);
        if (!source.type().isOAuth()) {
            throw new InvalidSourceException("Only a source of Gmail or Microsoft is connected at the provider");
        }
        var state = oauthState.create(tenantContext.current().orElseThrow(), PURPOSE, id, owner());
        return new SourceConnectDto(oauthClient.authorizationUrl(source.type(), state, source.username(), oauthState.codeVerifier(state)).toString());
    }

    /** The consent was given: the code is swapped for the refresh token, which is kept in place of a password. */
    public void completeConnection(OAuthState.Content content, String code) {
        var source = repository.findByIdAndOwner(content.subjectId(), content.owner())
                .orElseThrow(() -> new SourceNotFoundException(content.subjectId()));
        var token = oauthClient.refreshToken(source.type(), code, content.codeVerifier());
        repository.save(source.toBuilder().password(encryption.encrypt(token)).build());
        notifications.resolve(NotificationKind.SOURCE_RECONNECT, source.id());
    }

    public void deleteSource(UUID id) {
        repository.delete(find(id));
        notifications.resolve(NotificationKind.SOURCE_RECONNECT, id);
    }

    /** A mail source needs a host, a calendar source an https address without credentials; the server may reach the host. */
    private void checkTarget(Source source) {
        if (source.type().usesUrl()) {
            var uri = parse(source.url());
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
                throw new InvalidSourceException("A calendar or repository needs an https address with a host and without user info");
            }
            hostPolicy.check(uri.getHost());
        } else if (source.type().isMail()) {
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
