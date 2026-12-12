package de.kirchrath.andy.platform.api;

import java.util.Optional;
import java.util.UUID;

/** The limits the operator set for a tenant; given by the tenant register, empty where none was set (then the defaults apply). */
public interface TenantLimits {

    /** The largest file the tenant may store, in bytes. */
    Optional<Long> maxFileSizeBytes(UUID tenantId);

    /** Whether the operator allows the tenant to use Ollama at an address of its own choice. */
    boolean ollamaAllowed(UUID tenantId);
}
