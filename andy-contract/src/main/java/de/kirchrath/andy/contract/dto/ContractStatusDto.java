package de.kirchrath.andy.contract.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum ContractStatusDto {
    ACTIVE,
    CANCELLED,
    ENDED
}
