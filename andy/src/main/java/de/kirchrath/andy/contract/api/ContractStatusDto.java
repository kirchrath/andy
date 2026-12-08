package de.kirchrath.andy.contract.api;

import io.swagger.v3.oas.annotations.media.Schema;

/** {@code ENDED}: terminated, and the end date has passed (derived, never stored). */
@Schema(enumAsRef = true)
public enum ContractStatusDto {
    ACTIVE,
    TERMINATED,
    ENDED
}
