package de.kirchrath.andy.admin.converter;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.admin.data.entity.Tenant;
import de.kirchrath.andy.admin.data.entity.TenantStatus;
import de.kirchrath.andy.admin.dto.TenantCreateDto;
import de.kirchrath.andy.admin.dto.TenantDto;
import de.kirchrath.andy.admin.dto.TenantEventDto;
import de.kirchrath.andy.admin.dto.TenantListItemDto;
import de.kirchrath.andy.admin.dto.TenantUpdateDto;

@Component
public class TenantConverter {

    private final TenantMapper tenantMapper;

    public TenantConverter(TenantMapper tenantMapper) {
        this.tenantMapper = tenantMapper;
    }

    /** A new tenant that is still being set up in Keycloak and andy. */
    public Tenant fromCreate(TenantCreateDto create, long defaultMaxFileSizeBytes) {
        return Tenant.builder()
                .name(create.name())
                .maxFileSizeBytes(create.maxFileSizeBytes() == null ? defaultMaxFileSizeBytes : create.maxFileSizeBytes())
                .ollamaAllowed(Boolean.TRUE.equals(create.ollamaAllowed()))
                .ownerEmail(create.ownerEmail())
                .note(create.note())
                .status(TenantStatus.PROVISIONING)
                .build();
    }

    /** The data the operator may change; the e-mail of the first owner and the status stay. */
    public Tenant applyUpdate(Tenant tenant, TenantUpdateDto update) {
        return tenant.toBuilder()
                .name(update.name())
                .maxFileSizeBytes(update.maxFileSizeBytes())
                .ollamaAllowed(update.ollamaAllowed())
                .note(update.note())
                .build();
    }

    public TenantDto toDto(Tenant tenant) {
        return tenantMapper.toDto(tenant);
    }

    public TenantEventDto toEventDto(Tenant tenant) {
        return tenantMapper.toEventDto(tenant);
    }

    public TenantListItemDto toListItemDto(Tenant tenant) {
        return tenantMapper.toListItemDto(tenant);
    }
}
