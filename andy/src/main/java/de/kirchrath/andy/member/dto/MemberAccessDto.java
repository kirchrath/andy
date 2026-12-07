package de.kirchrath.andy.member.dto;

import java.util.UUID;

import de.kirchrath.andy.platform.api.TenantRole;

/** The signed-in member accessing the tenant, from the token: account ({@code sub}), e-mail, names and role. */
public record MemberAccessDto(UUID id, String email, String firstName, String lastName, TenantRole role) {
}
