package de.kirchrath.andy.tenant.api;

import io.swagger.v3.oas.annotations.media.Schema;

/** What andy reports to andy-admin about a tenant. */
@Schema(enumAsRef = true)
public enum TenantStatusDto {
    READY,
    FAILED,
    DELETION_REQUESTED,
    DELETED
}
