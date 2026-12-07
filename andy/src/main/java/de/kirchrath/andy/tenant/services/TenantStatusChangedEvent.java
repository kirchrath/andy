package de.kirchrath.andy.tenant.services;

import de.kirchrath.andy.tenant.api.TenantStatusEventDto;

/** Raised inside the transaction; the status is published once it is committed. */
public record TenantStatusChangedEvent(TenantStatusEventDto status) {
}
