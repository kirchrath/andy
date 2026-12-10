package de.kirchrath.andy.admin.services;

import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.admin.config.TenantProperties;
import de.kirchrath.andy.admin.converter.TenantConverter;
import de.kirchrath.andy.admin.data.entity.Tenant;
import de.kirchrath.andy.admin.data.entity.TenantStatus;
import de.kirchrath.andy.admin.data.repository.TenantRepository;
import de.kirchrath.andy.admin.dto.ResourceReferenceDto;
import de.kirchrath.andy.admin.dto.TenantCreateDto;
import de.kirchrath.andy.admin.dto.TenantDto;
import de.kirchrath.andy.admin.dto.TenantListDto;
import de.kirchrath.andy.admin.dto.TenantUpdateDto;
import de.kirchrath.andy.admin.dto.andy.TenantStatusEventDto;
import de.kirchrath.andy.admin.exception.TenantNotFoundException;
import de.kirchrath.andy.admin.exception.TenantTransitionException;
import de.kirchrath.andy.admin.exception.TenantVersionConflictException;
import de.kirchrath.andy.admin.outbound.TenantMemberships;
import lombok.extern.slf4j.Slf4j;

/**
 * The tenants, the actions of the operator on them and the status reported by andy; each action is only possible in
 * certain states.
 */
@Slf4j
@Service
@Transactional
public class TenantDomainService {

    private static final Sort LIST_ORDER = Sort.by(Sort.Order.asc("name"), Sort.Order.asc("createdDate"));

    private static final Set<TenantStatus> EDITABLE = Set.of(
            TenantStatus.PROVISIONING, TenantStatus.ACTIVE, TenantStatus.FAILED, TenantStatus.LOCKED,
            TenantStatus.DELETION_REQUESTED);

    private final TenantRepository tenantRepository;
    private final TenantConverter tenantConverter;
    private final TenantProperties tenantProperties;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;
    private final TenantMemberships tenantMemberships;

    public TenantDomainService(
            TenantRepository tenantRepository,
            TenantConverter tenantConverter,
            TenantProperties tenantProperties,
            TimeProvider timeProvider,
            ApplicationEventPublisher eventPublisher,
            TenantMemberships tenantMemberships) {
        this.tenantRepository = tenantRepository;
        this.tenantConverter = tenantConverter;
        this.tenantProperties = tenantProperties;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
        this.tenantMemberships = tenantMemberships;
    }

    @Transactional(readOnly = true)
    public TenantListDto listTenants(Pageable pageable) {
        var tenants = tenantRepository.findAll(
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), LIST_ORDER));
        var items = tenants.getContent().stream().map(tenantConverter::toListItemDto).toList();
        return new TenantListDto(items, tenants.getTotalPages(), tenants.getTotalElements());
    }

    @Transactional(readOnly = true)
    public TenantDto getTenant(UUID id) {
        return tenantConverter.toDto(findTenant(id));
    }

    public ResourceReferenceDto createTenant(TenantCreateDto create) {
        var tenant = saveAndPublish(tenantConverter.fromCreate(create, tenantProperties.defaultMaxFileSizeBytes()));
        return new ResourceReferenceDto(tenant.id());
    }

    public TenantDto updateTenant(UUID id, TenantUpdateDto update) {
        var tenant = findTenant(id);
        if (!tenant.version().equals(update.version())) {
            throw new TenantVersionConflictException(id, update.version(), tenant.version());
        }
        check(tenant, "be edited", EDITABLE);
        return save(tenantConverter.applyUpdate(tenant, update));
    }

    public TenantDto lockTenant(UUID id) {
        return transition(id, "be locked", Set.of(TenantStatus.ACTIVE),
                tenant -> tenant.withStatus(TenantStatus.LOCKED));
    }

    /** Also withdraws a requested deletion; only the operator can do that. */
    public TenantDto unlockTenant(UUID id) {
        return transition(id, "be unlocked", Set.of(TenantStatus.LOCKED, TenantStatus.DELETION_REQUESTED),
                tenant -> tenant.toBuilder().status(TenantStatus.ACTIVE).deleteAfter(null).build());
    }

    /** The tenant is locked at once and deleted after the delay, unless the operator deletes it earlier. */
    public TenantDto requestDeletion(UUID id) {
        return transition(id, "be requested for deletion",
                Set.of(TenantStatus.ACTIVE, TenantStatus.LOCKED, TenantStatus.FAILED), this::deletionRequested);
    }

    /** Deletes the tenants whose deletion delay is over. */
    public void deleteExpired() {
        tenantRepository.findAllByStatusAndDeleteAfterLessThanEqual(TenantStatus.DELETION_REQUESTED, timeProvider.now())
                .forEach(tenant -> {
                    log.info("Deletion delay of tenant {} is over; the tenant is deleted", tenant.id());
                    saveAndPublish(tenant.withStatus(TenantStatus.DELETING));
                });
    }

    private Tenant deletionRequested(Tenant tenant) {
        return tenant.toBuilder()
                .status(TenantStatus.DELETION_REQUESTED)
                .deleteAfter(timeProvider.now().plus(tenantProperties.deletionDelay()))
                .build();
    }

    public TenantDto deleteNow(UUID id) {
        return transition(id, "be deleted now", Set.of(TenantStatus.DELETION_REQUESTED),
                tenant -> tenant.withStatus(TenantStatus.DELETING));
    }

    public TenantDto retryProvisioning(UUID id) {
        return transition(id, "be provisioned again", Set.of(TenantStatus.FAILED),
                tenant -> tenant.withStatus(TenantStatus.PROVISIONING));
    }

    /**
     * A report that does not fit the status of the tenant (e.g. a repeated one) is only logged. An owner may request the
     * deletion of an active tenant in andy; it is handled like a request of the operator.
     */
    public void applyStatus(TenantStatusEventDto event) {
        var tenant = tenantRepository.findById(event.getId());
        if (tenant.isEmpty()) {
            log.warn("Status {} of unknown tenant {} is ignored", event.getStatus(), event.getId());
            return;
        }
        var current = tenant.get().status();
        var next = switch (event.getStatus()) {
            case READY -> current == TenantStatus.PROVISIONING ? TenantStatus.ACTIVE : null;
            case FAILED -> current == TenantStatus.PROVISIONING || current == TenantStatus.ACTIVE ? TenantStatus.FAILED : null;
            case DELETION_REQUESTED -> current == TenantStatus.ACTIVE ? TenantStatus.DELETION_REQUESTED : null;
            case DELETED -> current == TenantStatus.DELETING ? TenantStatus.DELETED : null;
        };
        if (next == null) {
            log.info("Status {} of tenant {} is ignored in status {}", event.getStatus(), event.getId(), current);
            return;
        }
        next = afterReport(tenant.get(), next);
        log.info("Tenant {} is {} now", event.getId(), next);
        saveAndPublish(next == TenantStatus.DELETION_REQUESTED
                ? deletionRequested(tenant.get())
                : tenant.get().withStatus(next));
    }

    /**
     * A ready tenant gets its first owner in Keycloak; if that fails, the tenant failed and the operator may retry. A
     * deleted tenant is removed from all accounts; if that fails, the report is retried.
     */
    private TenantStatus afterReport(Tenant tenant, TenantStatus next) {
        if (next == TenantStatus.DELETED) {
            tenantMemberships.removeTenant(tenant.id());
            return next;
        }
        if (next != TenantStatus.ACTIVE) {
            return next;
        }
        try {
            tenantMemberships.addOwner(tenant.id(), tenant.ownerEmail());
            return next;
        } catch (RuntimeException e) {
            log.error("Owner {} of tenant {} could not be set in Keycloak; the tenant failed", tenant.ownerEmail(),
                    tenant.id(), e);
            return TenantStatus.FAILED;
        }
    }

    private TenantDto transition(UUID id, String action, Set<TenantStatus> allowed, UnaryOperator<Tenant> change) {
        var tenant = findTenant(id);
        check(tenant, action, allowed);
        return save(change.apply(tenant));
    }

    private void check(Tenant tenant, String action, Set<TenantStatus> allowed) {
        if (!allowed.contains(tenant.status())) {
            throw new TenantTransitionException(tenant.id(), action, tenant.status().name());
        }
    }

    private Tenant findTenant(UUID id) {
        return tenantRepository.findById(id).orElseThrow(() -> new TenantNotFoundException(id));
    }

    private TenantDto save(Tenant tenant) {
        return tenantConverter.toDto(saveAndPublish(tenant));
    }

    private Tenant saveAndPublish(Tenant tenant) {
        var saved = tenantRepository.save(tenant);
        eventPublisher.publishEvent(new TenantChangedEvent(tenantConverter.toEventDto(saved)));
        return saved;
    }
}
