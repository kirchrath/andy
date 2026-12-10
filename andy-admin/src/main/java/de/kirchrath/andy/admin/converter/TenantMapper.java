package de.kirchrath.andy.admin.converter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.admin.data.entity.Tenant;
import de.kirchrath.andy.admin.dto.AuditDto;
import de.kirchrath.andy.admin.dto.TenantDataDto;
import de.kirchrath.andy.admin.dto.TenantDto;
import de.kirchrath.andy.admin.dto.TenantEventDataDto;
import de.kirchrath.andy.admin.dto.TenantEventDto;
import de.kirchrath.andy.admin.dto.TenantListItemDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface TenantMapper {

    TenantDataDto toDataDto(Tenant tenant);

    AuditDto toAuditDto(Tenant tenant);

    @Mapping(target = "data", source = "tenant")
    @Mapping(target = "audit", source = "tenant")
    TenantDto toDto(Tenant tenant);

    TenantListItemDto toListItemDto(Tenant tenant);

    TenantEventDataDto toEventDataDto(Tenant tenant);

    @Mapping(target = "data", source = "tenant")
    @Mapping(target = "audit", source = "tenant")
    TenantEventDto toEventDto(Tenant tenant);
}
