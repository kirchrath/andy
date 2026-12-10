package de.kirchrath.andy.tenant.dto;

import java.util.UUID;

/** An active tenant of the register. */
public record TenantSummaryDto(UUID id, String name) {
}
