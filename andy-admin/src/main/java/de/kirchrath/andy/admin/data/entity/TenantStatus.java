package de.kirchrath.andy.admin.data.entity;

/** Where a tenant stands; see andy-admin/AGENTS.md for the transitions. */
public enum TenantStatus {
    PROVISIONING,
    ACTIVE,
    FAILED,
    LOCKED,
    DELETION_REQUESTED,
    DELETING,
    DELETED
}
