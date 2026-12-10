package de.kirchrath.andy.tenant.data.entity;

/** ACTIVE: usable. LOCKED: locked by the operator or because its schema could not be migrated. */
public enum TenantState {
    ACTIVE,
    LOCKED
}
