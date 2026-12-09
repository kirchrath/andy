package de.kirchrath.andy.tenant.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum TenantRoleDto {
    OWNER,
    MEMBER
}
