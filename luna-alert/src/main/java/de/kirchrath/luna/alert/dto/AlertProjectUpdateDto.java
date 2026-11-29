package de.kirchrath.luna.alert.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** The project of an alert; a missing {@code projectId} removes it. */
public record AlertProjectUpdateDto(@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID projectId) {
}
