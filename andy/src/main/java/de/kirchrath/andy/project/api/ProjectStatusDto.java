package de.kirchrath.andy.project.api;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum ProjectStatusDto {
    PROPOSED,
    ACTIVE,
    ARCHIVED,
    REJECTED
}
