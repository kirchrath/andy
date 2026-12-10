package de.kirchrath.andy.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum TenantStatusDto {
    PROVISIONING,
    ACTIVE,
    FAILED,
    LOCKED,
    DELETION_REQUESTED,
    DELETING,
    DELETED
}
