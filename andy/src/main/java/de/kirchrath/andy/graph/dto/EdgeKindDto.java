package de.kirchrath.andy.graph.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum EdgeKindDto {
    IN_PROJECT,
    HAS_TAG,
    ON_DAY,
    OF_CONTRACT
}
