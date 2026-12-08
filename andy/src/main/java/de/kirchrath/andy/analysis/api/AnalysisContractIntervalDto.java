package de.kirchrath.andy.analysis.api;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum AnalysisContractIntervalDto {
    ONCE,
    MONTHLY,
    QUARTERLY,
    YEARLY
}
