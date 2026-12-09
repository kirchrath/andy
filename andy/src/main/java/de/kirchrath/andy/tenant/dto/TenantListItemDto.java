package de.kirchrath.andy.tenant.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** A tenant the signed-in user is a member of, with the role of the user in it. */
public record TenantListItemDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TenantRoleDto role) {
}
