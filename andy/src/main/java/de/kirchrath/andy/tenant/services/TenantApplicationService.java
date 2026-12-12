package de.kirchrath.andy.tenant.services;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

import de.kirchrath.andy.tenant.dto.TenantSummaryDto;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.platform.api.TenantAvailability;
import de.kirchrath.andy.platform.api.TenantRole;
import de.kirchrath.andy.tenant.dto.admin.TenantEventDto;

@Service
public class TenantApplicationService {

    private final TenantDomainService domainService;

    public TenantApplicationService(TenantDomainService domainService) {
        this.domainService = domainService;
    }

    public void create(UUID id, String name) {
        domainService.create(id, name);
    }

    public void createLocal(UUID id, String name) {
        domainService.create(id, name);
    }

    public void rename(UUID id, String name) {
        domainService.rename(id, name);
    }

    public void deleteUnlessLast(UUID id) {
        domainService.deleteUnlessLast(id);
    }

    public void apply(TenantEventDto event) {
        domainService.apply(event);
    }

    public void migrateAll() {
        domainService.migrateAll();
    }

    public Optional<String> wrappedDataKey(UUID id) {
        return domainService.wrappedDataKey(id);
    }

    public Optional<Long> maxFileSizeBytes(UUID id) {
        return domainService.maxFileSizeBytes(id);
    }

    public boolean ollamaAllowed(UUID id) {
        return domainService.ollamaAllowed(id);
    }

    public long count() {
        return domainService.count();
    }

    public TenantAvailability availability(UUID id) {
        return domainService.availability(id);
    }

    public List<UUID> activeIds() {
        return domainService.activeIds();
    }

    public List<TenantSummaryDto> activeTenants() {
        return domainService.activeTenants();
    }

    public void lock(UUID id) {
        domainService.lock(id);
    }

    public void unlock(UUID id) {
        domainService.unlock(id);
    }

    public void delete(UUID id) {
        domainService.delete(id);
    }

    public void requestDeletion(UUID id, TenantRole role) {
        domainService.requestDeletion(id, role);
    }
}

