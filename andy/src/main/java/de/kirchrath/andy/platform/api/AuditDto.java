package de.kirchrath.andy.platform.api;

import java.time.OffsetDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The audit of an element, shared by all modules. {@code createdBy} and {@code lastModifiedBy}: the {@code sub} of the
 * user, or {@code system} without one.
 */
public record AuditDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) OffsetDateTime createdDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) OffsetDateTime lastModifiedDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String createdBy,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String lastModifiedBy,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Long version) {
}
