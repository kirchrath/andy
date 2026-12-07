package de.kirchrath.andy.tenant.services;

import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.platform.api.TenantAvailability;
import de.kirchrath.andy.tenant.api.TenantStatusDto;
import de.kirchrath.andy.tenant.api.TenantStatusEventDto;
import de.kirchrath.andy.tenant.data.entity.Tenant;
import de.kirchrath.andy.tenant.data.entity.TenantState;
import de.kirchrath.andy.tenant.data.repository.TenantRepository;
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

    public TenantDomainService(TenantRepository repository, TenantSchemas schemas, ApplicationEventPublisher events) {
        this.repository = repository;
        this.schemas = schemas;
        this.events = events;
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
        var tenant = Tenant.builder().id(id).name(name).schemaName(schemas.schemaName(id)).build();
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

    public long count() {
        return repository.count();
    }

    public TenantAvailability availability(UUID id) {
        return repository.findById(id)
                .map(tenant -> tenant.status() == TenantState.ACTIVE ? TenantAvailability.ACTIVE : TenantAvailability.LOCKED)
                .orElse(TenantAvailability.UNKNOWN);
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
