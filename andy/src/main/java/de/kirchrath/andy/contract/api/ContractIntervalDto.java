package de.kirchrath.andy.contract.api;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum ContractIntervalDto {
    ONCE,
    MONTHLY,
    QUARTERLY,
    YEARLY
}
