package de.kirchrath.andy.admin.services;

import de.kirchrath.andy.admin.dto.TenantEventDto;

/** A tenant was created or changed; published on Kafka after the commit. */
public record TenantChangedEvent(TenantEventDto tenant) {
}
