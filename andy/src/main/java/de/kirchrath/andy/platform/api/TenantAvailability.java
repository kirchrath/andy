package de.kirchrath.andy.platform.api;

/** Whether a tenant can be used: active, locked (e.g. a failed migration) or unknown (never created or deleted). */
public enum TenantAvailability {
    ACTIVE,
    LOCKED,
    UNKNOWN
}
