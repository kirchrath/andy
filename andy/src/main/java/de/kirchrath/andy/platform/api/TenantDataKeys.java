package de.kirchrath.andy.platform.api;

import java.util.Optional;
import java.util.UUID;

/** The wrapped data key of a tenant; given by the tenant register, empty for an unknown tenant. */
public interface TenantDataKeys {

    Optional<String> wrappedDataKey(UUID tenantId);
}
