package de.kirchrath.andy.admin.services;

import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import de.kirchrath.andy.admin.dto.ResourceReferenceDto;
import de.kirchrath.andy.admin.dto.TenantCreateDto;
import de.kirchrath.andy.admin.dto.TenantDto;
import de.kirchrath.andy.admin.dto.TenantListDto;
import de.kirchrath.andy.admin.dto.TenantUpdateDto;
import de.kirchrath.andy.admin.dto.andy.TenantStatusEventDto;

@Service
public class TenantApplicationService {

    private final TenantDomainService tenantDomainService;

    public TenantApplicationService(TenantDomainService tenantDomainService) {
        this.tenantDomainService = tenantDomainService;
    }

    public TenantListDto listTenants(Pageable pageable) {
        return tenantDomainService.listTenants(pageable);
    }

    public TenantDto getTenant(UUID id) {
        return tenantDomainService.getTenant(id);
    }

    public ResourceReferenceDto createTenant(TenantCreateDto create) {
        return tenantDomainService.createTenant(create);
    }

    public TenantDto updateTenant(UUID id, TenantUpdateDto update) {
        return tenantDomainService.updateTenant(id, update);
    }

    public TenantDto lockTenant(UUID id) {
        return tenantDomainService.lockTenant(id);
    }

    public TenantDto unlockTenant(UUID id) {
        return tenantDomainService.unlockTenant(id);
    }

    public TenantDto requestDeletion(UUID id) {
        return tenantDomainService.requestDeletion(id);
    }

    public TenantDto deleteNow(UUID id) {
        return tenantDomainService.deleteNow(id);
    }

    public TenantDto retryProvisioning(UUID id) {
        return tenantDomainService.retryProvisioning(id);
    }

    public void deleteExpired() {
        tenantDomainService.deleteExpired();
    }

    public void applyStatus(TenantStatusEventDto event) {
        tenantDomainService.applyStatus(event);
    }
}
