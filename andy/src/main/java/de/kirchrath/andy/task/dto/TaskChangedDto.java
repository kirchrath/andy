package de.kirchrath.andy.task.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** Signal to the clients that a task was created or changed; they load it via REST. */
public record TaskChangedDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id) {
}
