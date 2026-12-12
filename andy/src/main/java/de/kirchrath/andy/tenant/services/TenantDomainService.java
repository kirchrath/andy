package de.kirchrath.andy.tenant.services;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

import de.kirchrath.andy.tenant.dto.TenantSummaryDto;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.platform.api.TenantAvailability;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.platform.api.TenantRole;
import de.kirchrath.andy.tenant.api.TenantStatusDto;
import de.kirchrath.andy.tenant.api.TenantStatusEventDto;
import de.kirchrath.andy.tenant.data.entity.Tenant;
import de.kirchrath.andy.tenant.data.entity.TenantState;
import de.kirchrath.andy.tenant.data.repository.TenantRepository;
import de.kirchrath.andy.tenant.dto.admin.TenantEventDto;
import de.kirchrath.andy.tenant.exception.LastTenantException;
import de.kirchrath.andy.tenant.exception.TenantForbiddenException;
import de.kirchrath.andy.tenant.exception.TenantNotFoundException;
import lombok.extern.slf4j.Slf4j;

/**
 * The register of the tenants and their schemas. A tenant whose schema cannot be migrated is locked and reported as
 * {@link TenantStatusDto#FAILED}; the other tenants are not affected.
 */
@Slf4j
@Service
@Transactional
public class TenantDomainService {

    private final TenantRepository repository;
    private final TenantSchemas schemas;
    private final ApplicationEventPublisher events;
    private final TenantEncryption encryption;

    public TenantDomainService(TenantRepository repository, TenantSchemas schemas, ApplicationEventPublisher events,
            TenantEncryption encryption) {
        this.repository = repository;
        this.schemas = schemas;
        this.events = events;
        this.encryption = encryption;
    }

    /** Registers a tenant and sets up its schema; a repeated call only reports a ready tenant again. */
    public void create(UUID id, String name) {
        var existing = repository.findById(id);
        if (existing.isPresent()) {
            if (existing.get().status() == TenantState.ACTIVE) {
                report(id, TenantStatusDto.READY);
            }
            return;
        }
        var tenant = newTenant(id).name(name).build();
        repository.save(tenant.withStatus(migrate(tenant)));
    }

    /** At start: brings the global schema and then the schemas of all active tenants up to date. */
    public void migrateAll() {
        schemas.migrateGlobal();
        repository.findAllByStatus(TenantState.ACTIVE).forEach(tenant -> {
            if (migrate(tenant) == TenantState.LOCKED) {
                repository.save(tenant.withStatus(TenantState.LOCKED));
            }
        });
    }

    /**
     * Follows the state of a tenant in andy-admin: sets it up, locks, unlocks or deletes it and keeps its name and file
     * size. An event that is not newer than the last applied one (e.g. one overtaken on the retry topic) is dropped.
     */
    public void apply(TenantEventDto event) {
        var id = event.getId();
        var version = event.getAudit().getVersion();
        var existing = repository.findById(id);
        if (existing.isPresent() && existing.get().adminVersion() != null && existing.get().adminVersion() >= version) {
            log.debug("Ignored tenant {} of andy-admin in version {}; version {} was applied already", id, version,
                    existing.get().adminVersion());
            return;
        }
        var status = event.getData().getStatus();
        if (existing.isEmpty()) {
            applyToUnknown(event);
            return;
        }
        var tenant = withAdminData(existing.get(), event);
        switch (status) {
            case PROVISIONING -> repository.save(tenant.withStatus(
                    tenant.status() == TenantState.ACTIVE ? readyAgain(tenant) : migrate(tenant)));
            case ACTIVE -> repository.save(tenant.status() == TenantState.ACTIVE ? tenant : tenant.withStatus(migrate(tenant)));
            case LOCKED, DELETION_REQUESTED -> repository.save(tenant.withStatus(TenantState.LOCKED));
            case DELETING -> delete(id);
            // FAILED and DELETED only report what andy did; the data is kept.
            default -> repository.save(tenant);
        }
    }

    /** Only a tenant to set up is created; one to delete is reported as deleted, so andy-admin can finish. */
    private void applyToUnknown(TenantEventDto event) {
        switch (event.getData().getStatus()) {
            case PROVISIONING -> {
                var tenant = withAdminData(newTenant(event.getId()).build(), event);
                repository.save(tenant.withStatus(migrate(tenant)));
            }
            case DELETING -> report(event.getId(), TenantStatusDto.DELETED);
            default -> log.warn("Tenant {} in status {} of andy-admin is unknown", event.getId(), event.getData().getStatus());
        }
    }

    /** A new tenant gets its schema name and its own data key. */
    private Tenant.TenantBuilder newTenant(UUID id) {
        return Tenant.builder().id(id).schemaName(schemas.schemaName(id)).dataKey(encryption.newWrappedDataKey(id));
    }

    private Tenant withAdminData(Tenant tenant, TenantEventDto event) {
        return tenant.toBuilder()
                .name(event.getData().getName())
                .maxFileSizeBytes(event.getData().getMaxFileSizeBytes())
                .ollamaAllowed(Boolean.TRUE.equals(event.getData().getOllamaAllowed()))
                .adminVersion(event.getAudit().getVersion())
                .build();
    }

    /** andy-admin may ask again, e.g. after it missed the report; the tenant is ready already. */
    private TenantState readyAgain(Tenant tenant) {
        report(tenant.id(), TenantStatusDto.READY);
        return TenantState.ACTIVE;
    }

    /**
     * The wrapped data key of a tenant. In a transaction of its own: it is asked inside transactions of the tenant, whose
     * connection uses the schema of the tenant instead of the register.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public Optional<String> wrappedDataKey(UUID id) {
        return repository.findById(id).map(Tenant::dataKey);
    }

    /** Like the data key, asked for inside the transaction of a tenant. */
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public Optional<Long> maxFileSizeBytes(UUID id) {
        return repository.findById(id).map(Tenant::maxFileSizeBytes);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public boolean ollamaAllowed(UUID id) {
        return repository.findById(id).map(Tenant::ollamaAllowed).orElse(false);
    }

    public long count() {
        return repository.count();
    }

    public TenantAvailability availability(UUID id) {
        return repository.findById(id)
                .map(tenant -> tenant.status() == TenantState.ACTIVE ? TenantAvailability.ACTIVE : TenantAvailability.LOCKED)
                .orElse(TenantAvailability.UNKNOWN);
    }

    /** The ids of the tenants that are not locked, in a stable order. */
    @Transactional(readOnly = true)
    public List<UUID> activeIds() {
        return repository.findAllByStatus(TenantState.ACTIVE).stream().map(Tenant::id).sorted().toList();
    }

    @Transactional(readOnly = true)
    public List<TenantSummaryDto> activeTenants() {
        return repository.findAllByStatus(TenantState.ACTIVE).stream().map(tenant -> new TenantSummaryDto(tenant.id(), tenant.name())).toList();
    }

    public void lock(UUID id) {
        repository.findById(id).ifPresentOrElse(
                tenant -> repository.save(tenant.withStatus(TenantState.LOCKED)),
                () -> log.warn("Tenant {} to lock is unknown", id));
    }

    /** Migrates the schema of a locked tenant and activates it if that succeeds. */
    public void unlock(UUID id) {
        repository.findById(id).ifPresentOrElse(
                tenant -> repository.save(tenant.withStatus(migrate(tenant))),
                () -> log.warn("Tenant {} to unlock is unknown", id));
    }

    /** Drops the schema of a tenant and removes it from the register for good. */
    public void delete(UUID id) {
        repository.findById(id).ifPresentOrElse(tenant -> {
            schemas.drop(tenant.schemaName());
            repository.delete(tenant);
            report(id, TenantStatusDto.DELETED);
        }, () -> log.warn("Tenant {} to delete is unknown", id));
    }

    /** Local edition: renames a tenant. */
    public void rename(UUID id, String name) {
        var tenant = repository.findById(id).orElseThrow(() -> new TenantNotFoundException("Tenant " + id + " is unknown"));
        repository.save(tenant.toBuilder().name(name).build());
    }

    /** Local edition: deletes a tenant with its schema and data key at once, but never the last one. */
    public void deleteUnlessLast(UUID id) {
        if (!repository.existsById(id)) {
            throw new TenantNotFoundException("Tenant " + id + " is unknown");
        }
        if (repository.count() <= 1) {
            throw new LastTenantException("The last tenant is not deleted");
        }
        delete(id);
    }

    /**
     * An owner asks andy-admin to delete the tenant after the deletion delay; the tenant is locked only once andy-admin
     * accepted it, and the requesting owner is known to andy-admin from the user of the event.
     */
    public void requestDeletion(UUID id, TenantRole role) {
        if (role != TenantRole.OWNER) {
            throw new TenantForbiddenException("Only an owner may request the deletion of the tenant");
        }
        report(id, TenantStatusDto.DELETION_REQUESTED);
    }

    private TenantState migrate(Tenant tenant) {
        try {
            schemas.migrate(tenant.schemaName());
            report(tenant.id(), TenantStatusDto.READY);
            return TenantState.ACTIVE;
        } catch (RuntimeException e) {
            log.error("Schema {} of tenant {} could not be migrated; the tenant is locked", tenant.schemaName(),
                    tenant.id(), e);
            report(tenant.id(), TenantStatusDto.FAILED);
            return TenantState.LOCKED;
        }
    }

    private void report(UUID id, TenantStatusDto status) {
        events.publishEvent(new TenantStatusChangedEvent(new TenantStatusEventDto(id, status)));
    }
}
