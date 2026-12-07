package de.kirchrath.andy.member.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** The names are missing as long as an invited member has not accessed the tenant. */
public record MemberListItemDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String email,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String firstName,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String lastName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) MemberRoleDto role,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) MemberStatusDto status) {
}
